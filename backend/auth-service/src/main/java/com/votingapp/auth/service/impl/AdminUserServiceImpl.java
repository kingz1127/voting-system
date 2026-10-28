package com.votingapp.auth.service.impl;

import com.votingapp.auth.dto.AdminInviteRequest;
import com.votingapp.auth.dto.AdminInviteResponse;
import com.votingapp.auth.dto.AdminUpdateRequest;
import com.votingapp.auth.dto.AdminUserResponse;
import com.votingapp.auth.entity.AdminAssignment;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.AdminScopeType;
import com.votingapp.auth.repository.AdminAssignmentRepository;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.service.AdminUserService;
import com.votingapp.auth.service.TempPasswordGenerator;
import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.enums.UserRole;
import com.votingapp.common.events.NotificationRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminUserServiceImpl implements AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserServiceImpl.class);
    private static final Duration TEMP_PASSWORD_TTL = Duration.ofHours(72);

    private final UserAccountRepository users;
    private final AdminAssignmentRepository assignments;
    private final PasswordEncoder passwordEncoder;
    private final TempPasswordGenerator tempPasswordGenerator;
    private final KafkaTemplate<String, Object> kafka;
    private final Clock clock;

    public AdminUserServiceImpl(UserAccountRepository users,
                                AdminAssignmentRepository assignments,
                                PasswordEncoder passwordEncoder,
                                TempPasswordGenerator tempPasswordGenerator,
                                KafkaTemplate<String, Object> kafka,
                                Clock clock) {
        this.users = users;
        this.assignments = assignments;
        this.passwordEncoder = passwordEncoder;
        this.tempPasswordGenerator = tempPasswordGenerator;
        this.kafka = kafka;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AdminInviteResponse invite(AdminInviteRequest request,
                                      UUID callerId,
                                      String correlationId) {
        String email = request.email().trim().toLowerCase();

        if (users.existsByEmail(email)) {
            throw new DuplicateAdminException(
                    "An account with this email already exists");
        }
        if (users.existsByLoginId(email)) {
            throw new DuplicateAdminException(
                    "An account with this login ID already exists");
        }

        Instant now = Instant.now(clock);
        Instant expiresAt = now.plus(TEMP_PASSWORD_TTL);

        String tempPassword = tempPasswordGenerator.generate();
        String passwordHash = passwordEncoder.encode(tempPassword);

        UserAccount admin = new UserAccount(
                email,                     // loginId = email (see decision in docs)
                passwordHash,
                UserRole.ADMIN,
                UserAccount.AccountStatus.PENDING_VERIFICATION,
                null,                      // appIdentityNumber
                email,                     // email
                false,                     // firstLoginCompleted = false
                now
        );
        UserAccount saved = users.saveAndFlush(admin);

        UserAccount assigner = users.findById(callerId)
                .orElseThrow(() -> new IllegalStateException(
                        "Caller not found: " + callerId));

        AdminAssignment assignment = new AdminAssignment(
                saved,
                request.scopeType(),
                request.scopeValue(),
                assigner,
                request.notes(),
                now
        );
        assignments.saveAndFlush(assignment);

        publishInvitationNotification(saved, tempPassword, request, callerId);

        log.info("Admin invited: userId={} email={} scope={}:{} by={} correlationId={}",
                saved.getId(), email,
                request.scopeType(), request.scopeValue(),
                callerId, correlationId);

        return new AdminInviteResponse(
                saved.getId(),
                email,
                request.scopeType(),
                request.scopeValue(),
                now,
                expiresAt,
                "Invitation sent. Temporary password expires at " + expiresAt
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminUserResponse> listAdmins() {
        // Query all users where role = ADMIN. Repositories don't have a
        // direct findByRole, so we fetch all and filter (small dataset).
        return users.findAll().stream()
                .filter(u -> u.getRole() == UserRole.ADMIN)
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AdminUserResponse getAdmin(UUID userId) {
        UserAccount admin = users.findById(userId)
                .orElseThrow(() -> new AdminNotFoundException("Admin not found"));
        if (admin.getRole() != UserRole.ADMIN) {
            throw new AdminNotFoundException("Not an admin account");
        }
        return toResponse(admin);
    }

    @Override
    @Transactional
    public AdminUserResponse updateAdmin(UUID userId,
                                         AdminUpdateRequest request,
                                         UUID callerId,
                                         String correlationId) {
        UserAccount admin = users.findById(userId)
                .orElseThrow(() -> new AdminNotFoundException("Admin not found"));
        if (admin.getRole() != UserRole.ADMIN) {
            throw new InvalidAdminOperationException(
                    "Can only update ADMIN accounts via this endpoint");
        }

        Instant now = Instant.now(clock);
        boolean changed = false;

        if (request.email() != null && !request.email().isBlank()) {
            String newEmail = request.email().trim().toLowerCase();
            if (!newEmail.equalsIgnoreCase(admin.getEmail())) {
                if (users.existsByEmail(newEmail)) {
                    throw new DuplicateAdminException(
                            "An account with this email already exists");
                }
                admin.setEmail(newEmail, now);
                admin.setFirstLoginCompleted(false, now);
                changed = true;
            }
        }

        if (request.addScopeType() != null && request.addScopeValue() != null) {
            UserAccount assigner = users.findById(callerId)
                    .orElseThrow(() -> new IllegalStateException("Caller not found"));
            AdminAssignment assignment = new AdminAssignment(
                    admin,
                    request.addScopeType(),
                    request.addScopeValue(),
                    assigner,
                    request.notes(),
                    now
            );
            assignments.saveAndFlush(assignment);
            changed = true;
        }

        if (request.revokeAssignmentId() != null) {
            AdminAssignment toRevoke = assignments.findById(request.revokeAssignmentId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Assignment not found: " + request.revokeAssignmentId()));
            if (!toRevoke.getAdmin().getId().equals(userId)) {
                throw new InvalidAdminOperationException(
                        "Assignment does not belong to this admin");
            }
            if (!toRevoke.isActive()) {
                throw new InvalidAdminOperationException(
                        "Assignment is already revoked");
            }
            toRevoke.revoke(now);
            assignments.saveAndFlush(toRevoke);
            changed = true;
        }

        if (!changed) {
            throw new InvalidAdminOperationException(
                    "No changes specified in update request");
        }

        UserAccount saved = users.saveAndFlush(admin);
        log.info("Admin updated: userId={} by={} correlationId={}",
                userId, callerId, correlationId);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void suspendAdmin(UUID userId, UUID callerId, String correlationId) {
        UserAccount admin = users.findById(userId)
                .orElseThrow(() -> new AdminNotFoundException("Admin not found"));
        if (admin.getRole() != UserRole.ADMIN) {
            throw new InvalidAdminOperationException(
                    "Can only suspend ADMIN accounts via this endpoint");
        }
        if (admin.getId().equals(callerId)) {
            throw new InvalidAdminOperationException(
                    "Super Admin cannot suspend themselves");
        }
        if (admin.getStatus() == UserAccount.AccountStatus.SUSPENDED) {
            throw new InvalidAdminOperationException("Account is already suspended");
        }

        Instant now = Instant.now(clock);
        admin.setStatus(UserAccount.AccountStatus.SUSPENDED, now);
        users.saveAndFlush(admin);

        log.info("Admin suspended: userId={} by={} correlationId={}",
                userId, callerId, correlationId);
    }

    @Override
    @Transactional
    public void reactivateAdmin(UUID userId, UUID callerId, String correlationId) {
        UserAccount admin = users.findById(userId)
                .orElseThrow(() -> new AdminNotFoundException("Admin not found"));
        if (admin.getRole() != UserRole.ADMIN) {
            throw new InvalidAdminOperationException(
                    "Can only reactivate ADMIN accounts via this endpoint");
        }
        if (admin.getStatus() == UserAccount.AccountStatus.ACTIVE) {
            throw new InvalidAdminOperationException("Account is already active");
        }

        Instant now = Instant.now(clock);
        admin.setStatus(UserAccount.AccountStatus.ACTIVE, now);
        users.saveAndFlush(admin);

        log.info("Admin reactivated: userId={} by={} correlationId={}",
                userId, callerId, correlationId);
    }

    private void publishInvitationNotification(UserAccount admin,
                                               String tempPassword,
                                               AdminInviteRequest request,
                                               UUID callerId) {
        String invitedByLogin = users.findById(callerId)
                .map(UserAccount::getLoginId)
                .orElse("System");

        Map<String, String> templateData = new HashMap<>();
        templateData.put("tempPassword", tempPassword);
        templateData.put("loginId", admin.getLoginId());
        templateData.put("scopeType", request.scopeType().name());
        templateData.put("scopeValue", request.scopeValue());
        templateData.put("invitedBy", invitedByLogin);
        templateData.put("expiryHours", "72");

        NotificationRequestedEvent event = new NotificationRequestedEvent(
                UUID.randomUUID(),
                admin.getEmail(),
                "ADMIN_INVITATION",
                "EMAIL",
                templateData,
                Instant.now(clock)
        );

        try {
            kafka.send(KafkaTopics.NOTIFICATION_REQUESTED, admin.getId().toString(), event);
            log.info("ADMIN_INVITATION notification published: userId={}", admin.getId());
        } catch (RuntimeException e) {
            // Log but don't fail the whole transaction. The account exists.
            // Super Admin can revoke + re-invite if the email never arrives.
            log.error("Failed to publish ADMIN_INVITATION for userId={}: {}",
                    admin.getId(), e.getMessage());
            throw e;  // actually, throwing is better — the invitation is useless without email
        }
    }

    private AdminUserResponse toResponse(UserAccount user) {
        List<AdminUserResponse.Scope> activeScopes = assignments
                .findByAdmin_IdAndRevokedAtIsNull(user.getId())
                .stream()
                .map(a -> new AdminUserResponse.Scope(
                        a.getId(),
                        a.getScopeType(),
                        a.getScopeValue(),
                        a.getAssignedAt(),
                        a.getNotes()))
                .toList();

        return new AdminUserResponse(
                user.getId(),
                user.getLoginId(),
                user.getEmail(),
                user.getStatus().name(),
                user.isFirstLoginCompleted(),
                activeScopes,
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
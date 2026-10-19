package com.votingapp.auth.service.impl;

import com.votingapp.auth.entity.AdminAssignment;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.AdminScopeType;
import com.votingapp.auth.repository.AdminAssignmentRepository;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.service.AdminAssignmentService;
import com.votingapp.common.enums.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AdminAssignmentServiceImpl implements AdminAssignmentService {

    private static final Logger log = LoggerFactory.getLogger(AdminAssignmentServiceImpl.class);

    private final AdminAssignmentRepository assignments;
    private final UserAccountRepository users;
    private final Clock clock;

    public AdminAssignmentServiceImpl(AdminAssignmentRepository assignments,
                                      UserAccountRepository users,
                                      Clock clock) {
        this.assignments = assignments;
        this.users = users;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AdminAssignment assignAdmin(String adminLoginId,
                                       AdminScopeType scopeType,
                                       String scopeValue,
                                       UUID assignerId,
                                       String notes) {
        requireNonBlank(adminLoginId, "adminLoginId");
        requireNonNull(assignerId, "assignerId");
        if (scopeType == null) {
            throw new IllegalArgumentException("scopeType is required");
        }
        requireNonBlank(scopeValue, "scopeValue");

        UserAccount admin = users.findByLoginId(adminLoginId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown admin"));
        UserAccount assigner = users.findById(assignerId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown assigner"));

        if (admin.getRole() != UserRole.ADMIN) {
            throw new IllegalArgumentException("Target user is not an ADMIN");
        }
        if (assigner.getRole() != UserRole.SUPER_ADMIN) {
            throw new IllegalStateException("Only SUPER_ADMIN can assign admins");
        }
        if (admin.getId().equals(assigner.getId())) {
            throw new IllegalArgumentException("A Super Admin cannot assign themselves as Admin");
        }

        boolean duplicate = assignments
                .existsByAdmin_IdAndScopeTypeAndScopeValueAndRevokedAtIsNull(
                        admin.getId(), scopeType, scopeValue);
        if (duplicate) {
            throw new IllegalStateException("Admin already has an active assignment for this scope");
        }

        Instant now = Instant.now(clock);
        AdminAssignment assignment = new AdminAssignment(
                admin, scopeType, scopeValue, assigner, notes, now);
        AdminAssignment saved = assignments.saveAndFlush(assignment);

        log.info("Admin assignment created: id={} adminLoginId={} scopeType={} scopeValue={} byUserId={}",
                saved.getId(), adminLoginId, scopeType, scopeValue, assignerId);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminAssignment> listActiveAssignments(UUID adminId) {
        return assignments.findByAdmin_IdAndRevokedAtIsNull(adminId);
    }

    @Override
    @Transactional
    public AdminAssignment revokeAssignment(UUID assignmentId, UUID revokerId) {
        requireNonNull(assignmentId, "assignmentId");
        requireNonNull(revokerId, "revokerId");

        AdminAssignment assignment = assignments.findById(assignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown assignment"));
        if (!assignment.isActive()) {
            throw new IllegalStateException("Assignment already revoked");
        }

        UserAccount revoker = users.findById(revokerId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown revoker"));

        boolean isOriginalAssigner =
                assignment.getAssignedBy().getId().equals(revoker.getId());
        boolean isSuperAdmin = revoker.getRole() == UserRole.SUPER_ADMIN;

        if (!isOriginalAssigner && !isSuperAdmin) {
            throw new IllegalStateException(
                    "Only the original assigner or a SUPER_ADMIN can revoke this assignment");
        }

        Instant now = Instant.now(clock);
        assignment.revoke(now);
        AdminAssignment saved = assignments.saveAndFlush(assignment);

        log.info("Admin assignment revoked: id={} byUserId={}", saved.getId(), revokerId);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isAdminScopedTo(UUID adminId, AdminScopeType scopeType, String scopeValue) {
        if (adminId == null || scopeType == null || scopeValue == null) {
            return false;
        }
        return assignments
                .existsByAdmin_IdAndScopeTypeAndScopeValueAndRevokedAtIsNull(
                        adminId, scopeType, scopeValue);
    }

    private static void requireNonNull(Object v, String name) {
        if (v == null) {
            throw new IllegalArgumentException(name + " is required");
        }
    }

    private static void requireNonBlank(String v, String name) {
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
    }
}
package com.votingapp.auth.service;

import com.votingapp.auth.dto.AdminInviteRequest;
import com.votingapp.auth.dto.AdminInviteResponse;
import com.votingapp.auth.entity.AdminAssignment;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.AdminScopeType;
import com.votingapp.auth.repository.AdminAssignmentRepository;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.service.impl.AdminUserServiceImpl;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AdminUserServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-10-27T00:00:00Z"), ZoneOffset.UTC);

    private UserAccountRepository users;
    private AdminAssignmentRepository assignments;
    private PasswordEncoder passwordEncoder;
    private TempPasswordGenerator tempPasswordGenerator;
    private KafkaTemplate<String, Object> kafka;
    private AdminUserServiceImpl service;

    private UUID superAdminId;
    private UserAccount superAdmin;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        users = mock(UserAccountRepository.class);
        assignments = mock(AdminAssignmentRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        tempPasswordGenerator = mock(TempPasswordGenerator.class);
        kafka = mock(KafkaTemplate.class);

        superAdminId = UUID.randomUUID();
        superAdmin = new UserAccount(
                "superadmin",
                "hash",
                UserRole.SUPER_ADMIN,
                UserAccount.AccountStatus.ACTIVE,
                null,
                "superadmin@example.com",
                true,
                Instant.now(CLOCK)
        );
        setId(superAdmin, superAdminId);

        when(users.findById(superAdminId)).thenReturn(Optional.of(superAdmin));
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-temp-password");
        when(tempPasswordGenerator.generate()).thenReturn("Temp-AbCdEf123456");
        when(users.saveAndFlush(any(UserAccount.class)))
                .thenAnswer(invocation -> {
                    UserAccount u = invocation.getArgument(0);
                    if (u.getId() == null) {
                        setId(u, UUID.randomUUID());
                    }
                    return u;
                });
        when(assignments.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        // KafkaTemplate.send returns CompletableFuture<SendResult>, not null.
        CompletableFuture<SendResult<String, Object>> future =
                CompletableFuture.completedFuture(null);
        when(kafka.send(anyString(), anyString(), any())).thenReturn(future);

        service = new AdminUserServiceImpl(
                users, assignments, passwordEncoder,
                tempPasswordGenerator, kafka, CLOCK);

        assertNotNull(service, "AdminUserServiceImpl failed to construct — "
                + "check that all dependencies are non-null and that "
                + "UserAccount has the 8-arg constructor with firstLoginCompleted");
    }

    // ─────────────────────────────────────────────────────────
    // Invite flow
    // ─────────────────────────────────────────────────────────

    @Test
    void inviteCreatesAdminWithPendingVerification() {
        when(users.existsByEmail(anyString())).thenReturn(false);
        when(users.existsByLoginId(anyString())).thenReturn(false);

        AdminInviteRequest req = new AdminInviteRequest(
                "funke@example.com",
                AdminScopeType.JURISDICTION,
                "NG/LA",
                "Lagos officer"
        );

        AdminInviteResponse resp = service.invite(req, superAdminId, "corr-1");

        assertNotNull(resp.userId(), "resp.userId should be a UUID");
        assertEquals("funke@example.com", resp.email());
        assertEquals(AdminScopeType.JURISDICTION, resp.scopeType());
        assertEquals("NG/LA", resp.scopeValue());
        assertNotNull(resp.tempPasswordExpiresAt());

        ArgumentCaptor<UserAccount> userCaptor = ArgumentCaptor.forClass(UserAccount.class);
        verify(users).saveAndFlush(userCaptor.capture());
        UserAccount created = userCaptor.getValue();
        assertEquals("funke@example.com", created.getLoginId());
        assertEquals("funke@example.com", created.getEmail());
        assertEquals(UserRole.ADMIN, created.getRole());
        assertEquals(UserAccount.AccountStatus.PENDING_VERIFICATION, created.getStatus());
        assertFalse(created.isFirstLoginCompleted());

        verify(assignments).saveAndFlush(any(AdminAssignment.class));
        verify(kafka).send(anyString(), anyString(), any());
    }

    @Test
    void inviteRejectsDuplicateEmail() {
        when(users.existsByEmail("existing@example.com")).thenReturn(true);

        AdminInviteRequest req = new AdminInviteRequest(
                "existing@example.com",
                AdminScopeType.JURISDICTION,
                "NG/LA",
                null
        );

        assertThrows(AdminUserService.DuplicateAdminException.class,
                () -> service.invite(req, superAdminId, "corr-2"));

        verify(users, never()).saveAndFlush(any());
        verify(assignments, never()).saveAndFlush(any());
        verify(kafka, never()).send(anyString(), anyString(), any());
    }

    @Test
    void inviteNormalizesEmailToLowercase() {
        when(users.existsByEmail(anyString())).thenReturn(false);
        when(users.existsByLoginId(anyString())).thenReturn(false);

        AdminInviteRequest req = new AdminInviteRequest(
                "FUNKE@EXAMPLE.COM",
                AdminScopeType.JURISDICTION,
                "NG/LA",
                null
        );

        service.invite(req, superAdminId, "corr-3");

        ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
        verify(users).saveAndFlush(captor.capture());
        assertEquals("funke@example.com", captor.getValue().getEmail());
        assertEquals("funke@example.com", captor.getValue().getLoginId());
    }

    // ─────────────────────────────────────────────────────────
    // Suspend / reactivate
    // ─────────────────────────────────────────────────────────

    @Test
    void suspendAdminSetsStatusToSuspended() {
        UUID adminId = UUID.randomUUID();
        UserAccount admin = new UserAccount(
                "admin1@example.com", "hash", UserRole.ADMIN,
                UserAccount.AccountStatus.ACTIVE, null,
                "admin1@example.com", true, Instant.now(CLOCK));
        setId(admin, adminId);
        when(users.findById(adminId)).thenReturn(Optional.of(admin));

        service.suspendAdmin(adminId, superAdminId, "corr-4");

        ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
        verify(users, atLeastOnce()).saveAndFlush(captor.capture());
        UserAccount saved = captor.getValue();
        assertEquals(UserAccount.AccountStatus.SUSPENDED, saved.getStatus());
    }

    @Test
    void suspendRejectsAlreadySuspended() {
        UUID adminId = UUID.randomUUID();
        UserAccount admin = new UserAccount(
                "admin1@example.com", "hash", UserRole.ADMIN,
                UserAccount.AccountStatus.SUSPENDED, null,
                "admin1@example.com", true, Instant.now(CLOCK));
        setId(admin, adminId);
        when(users.findById(adminId)).thenReturn(Optional.of(admin));

        assertThrows(AdminUserService.InvalidAdminOperationException.class,
                () -> service.suspendAdmin(adminId, superAdminId, "corr-5"));
    }

    @Test
    void reactivateAdminSetsStatusToActive() {
        UUID adminId = UUID.randomUUID();
        UserAccount admin = new UserAccount(
                "admin1@example.com", "hash", UserRole.ADMIN,
                UserAccount.AccountStatus.SUSPENDED, null,
                "admin1@example.com", true, Instant.now(CLOCK));
        setId(admin, adminId);
        when(users.findById(adminId)).thenReturn(Optional.of(admin));

        service.reactivateAdmin(adminId, superAdminId, "corr-6");

        ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
        verify(users, atLeastOnce()).saveAndFlush(captor.capture());
        UserAccount saved = captor.getValue();
        assertEquals(UserAccount.AccountStatus.ACTIVE, saved.getStatus());
    }

    @Test
    void reactivateRejectsAlreadyActive() {
        UUID adminId = UUID.randomUUID();
        UserAccount admin = new UserAccount(
                "admin1@example.com", "hash", UserRole.ADMIN,
                UserAccount.AccountStatus.ACTIVE, null,
                "admin1@example.com", true, Instant.now(CLOCK));
        setId(admin, adminId);
        when(users.findById(adminId)).thenReturn(Optional.of(admin));

        assertThrows(AdminUserService.InvalidAdminOperationException.class,
                () -> service.reactivateAdmin(adminId, superAdminId, "corr-7"));
    }

    @Test
    void suspendRejectsSuperAdminTarget() {
        UUID otherSuperAdminId = UUID.randomUUID();
        UserAccount otherSuperAdmin = new UserAccount(
                "superadmin2", "hash", UserRole.SUPER_ADMIN,
                UserAccount.AccountStatus.ACTIVE, null,
                "superadmin2@example.com", true, Instant.now(CLOCK));
        setId(otherSuperAdmin, otherSuperAdminId);
        when(users.findById(otherSuperAdminId)).thenReturn(Optional.of(otherSuperAdmin));

        assertThrows(AdminUserService.InvalidAdminOperationException.class,
                () -> service.suspendAdmin(otherSuperAdminId, superAdminId, "corr-8"));
    }

    private static void setId(UserAccount user, UUID id) {
        try {
            var f = UserAccount.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(user, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
    }
}
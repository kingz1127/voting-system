package com.votingapp.auth.service;

import com.votingapp.auth.entity.AdminAssignment;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.AdminScopeType;
import com.votingapp.auth.repository.AdminAssignmentRepository;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.service.impl.AdminAssignmentServiceImpl;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class AdminAssignmentServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private AdminAssignmentRepository assignments;
    private UserAccountRepository users;
    private AdminAssignmentServiceImpl service;

    @BeforeEach
    void setUp() {
        assignments = Mockito.mock(AdminAssignmentRepository.class);
        users = Mockito.mock(UserAccountRepository.class);
        service = new AdminAssignmentServiceImpl(assignments, users, CLOCK);
    }

    @Test
    void assignAdminRejectsBlankAdminLogin() {
        assertThrows(IllegalArgumentException.class, () -> service.assignAdmin(
                "", AdminScopeType.OFFICE, "office-1", UUID.randomUUID(), null));
    }

    @Test
    void assignAdminRejectsUnknownAdmin() {
        UserAccount superAdmin = superAdmin();
        when(users.findByLoginId("admin1")).thenReturn(Optional.empty());
        when(users.findById(superAdmin.getId())).thenReturn(Optional.of(superAdmin));

        assertThrows(IllegalArgumentException.class, () -> service.assignAdmin(
                "admin1", AdminScopeType.OFFICE, "office-1", superAdmin.getId(), null));
    }

    @Test
    void assignAdminRejectsNonSuperAdminAssigner() {
        UserAccount admin = admin("admin1");
        UserAccount notSuper = admin("notSuper");
        when(users.findByLoginId("admin1")).thenReturn(Optional.of(admin));
        when(users.findById(notSuper.getId())).thenReturn(Optional.of(notSuper));

        assertThrows(IllegalStateException.class, () -> service.assignAdmin(
                "admin1", AdminScopeType.OFFICE, "office-1", notSuper.getId(), null));
    }

    @Test
    void assignAdminRejectsSelfAssignment() {
        UserAccount superAdmin = superAdmin();
        when(users.findByLoginId(superAdmin.getLoginId())).thenReturn(Optional.of(superAdmin));
        when(users.findById(superAdmin.getId())).thenReturn(Optional.of(superAdmin));

        assertThrows(IllegalArgumentException.class, () -> service.assignAdmin(
                superAdmin.getLoginId(), AdminScopeType.OFFICE, "office-1",
                superAdmin.getId(), null));
    }

    @Test
    void assignAdminRejectsNonAdminTarget() {
        UserAccount voter = voter("voter1");
        UserAccount superAdmin = superAdmin();
        when(users.findByLoginId("voter1")).thenReturn(Optional.of(voter));
        when(users.findById(superAdmin.getId())).thenReturn(Optional.of(superAdmin));

        assertThrows(IllegalArgumentException.class, () -> service.assignAdmin(
                "voter1", AdminScopeType.OFFICE, "office-1", superAdmin.getId(), null));
    }

    @Test
    void assignAdminRejectsDuplicateActiveScope() {
        UserAccount admin = admin("admin1");
        UserAccount superAdmin = superAdmin();
        when(users.findByLoginId("admin1")).thenReturn(Optional.of(admin));
        when(users.findById(superAdmin.getId())).thenReturn(Optional.of(superAdmin));
        when(assignments.existsByAdmin_IdAndScopeTypeAndScopeValueAndRevokedAtIsNull(
                any(), any(), anyString())).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.assignAdmin(
                "admin1", AdminScopeType.OFFICE, "office-1", superAdmin.getId(), null));
    }

    @Test
    void assignAdminCreatesAssignment() {
        UserAccount admin = admin("admin1");
        UserAccount superAdmin = superAdmin();
        when(users.findByLoginId("admin1")).thenReturn(Optional.of(admin));
        when(users.findById(superAdmin.getId())).thenReturn(Optional.of(superAdmin));
        when(assignments.existsByAdmin_IdAndScopeTypeAndScopeValueAndRevokedAtIsNull(
                any(), any(), anyString())).thenReturn(false);
        when(assignments.saveAndFlush(any(AdminAssignment.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AdminAssignment result = service.assignAdmin(
                "admin1", AdminScopeType.OFFICE, "office-1", superAdmin.getId(), "note");

        assertNotNull(result);
        assertEquals(AdminScopeType.OFFICE, result.getScopeType());
        assertEquals("office-1", result.getScopeValue());
        assertEquals("note", result.getNotes());
    }

    @Test
    void revokeAssignmentRejectsNonAssignerNonSuper() {
        UserAccount admin = admin("admin1");
        UserAccount assigner = superAdmin();
        UserAccount other = admin("other");
        AdminAssignment assignment = new AdminAssignment(
                admin, AdminScopeType.OFFICE, "office-1", assigner, null, Instant.now(CLOCK));
        UUID id = UUID.randomUUID();
        setIdOnAssignment(assignment, id);

        when(assignments.findById(id)).thenReturn(Optional.of(assignment));
        when(users.findById(other.getId())).thenReturn(Optional.of(other));

        assertThrows(IllegalStateException.class,
                () -> service.revokeAssignment(id, other.getId()));
    }

    @Test
    void revokeAssignmentAllowsOriginalAssigner() {
        UserAccount admin = admin("admin1");
        UserAccount assigner = superAdmin();
        AdminAssignment assignment = new AdminAssignment(
                admin, AdminScopeType.OFFICE, "office-1", assigner, null, Instant.now(CLOCK));
        UUID id = UUID.randomUUID();
        setIdOnAssignment(assignment, id);

        when(assignments.findById(id)).thenReturn(Optional.of(assignment));
        when(users.findById(assigner.getId())).thenReturn(Optional.of(assigner));
        when(assignments.saveAndFlush(any(AdminAssignment.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AdminAssignment result = service.revokeAssignment(id, assigner.getId());
        assertFalse(result.isActive());
    }

    @Test
    void revokeAssignmentRejectsAlreadyRevoked() {
        UserAccount admin = admin("admin1");
        UserAccount assigner = superAdmin();
        AdminAssignment assignment = new AdminAssignment(
                admin, AdminScopeType.OFFICE, "office-1", assigner, null, Instant.now(CLOCK));
        assignment.revoke(Instant.now(CLOCK).plusSeconds(1));
        UUID id = UUID.randomUUID();
        setIdOnAssignment(assignment, id);

        when(assignments.findById(id)).thenReturn(Optional.of(assignment));

        assertThrows(IllegalStateException.class,
                () -> service.revokeAssignment(id, assigner.getId()));
    }

    @Test
    void isAdminScopedToReturnsTrueWhenAssignmentExists() {
        UUID adminId = UUID.randomUUID();
        when(assignments.existsByAdmin_IdAndScopeTypeAndScopeValueAndRevokedAtIsNull(
                adminId, AdminScopeType.OFFICE, "office-1")).thenReturn(true);

        assertEquals(true,
                service.isAdminScopedTo(adminId, AdminScopeType.OFFICE, "office-1"));
    }

    @Test
    void isAdminScopedToReturnsFalseOnNulls() {
        assertEquals(false, service.isAdminScopedTo(null, AdminScopeType.OFFICE, "x"));
        assertEquals(false, service.isAdminScopedTo(UUID.randomUUID(), null, "x"));
        assertEquals(false, service.isAdminScopedTo(UUID.randomUUID(), AdminScopeType.OFFICE, null));
    }

    // ---------- helpers ----------

    private UserAccount admin(String loginId) {
        return makeAccount(loginId, UserRole.ADMIN);
    }

    private UserAccount superAdmin() {
        return makeAccount("super1", UserRole.SUPER_ADMIN);
    }

    private UserAccount voter(String loginId) {
        return makeAccount(loginId, UserRole.VOTER);
    }

    private static UserAccount makeAccount(String loginId, UserRole role) {
        UserAccount acc = new UserAccount(
                loginId, "hash", role,
                UserAccount.AccountStatus.ACTIVE, null, Instant.now(CLOCK));
        setId(acc, UUID.randomUUID());
        return acc;
    }

    private static void setId(UserAccount u, UUID id) {
        try {
            Field f = UserAccount.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(u, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
    }

    private static void setIdOnAssignment(AdminAssignment a, UUID id) {
        try {
            Field f = AdminAssignment.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(a, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
    }
}
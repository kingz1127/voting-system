package com.votingapp.auth.entity;

import com.votingapp.auth.enums.AdminScopeType;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminAssignmentTest {

    private static final Instant NOW = Instant.parse("2027-01-01T00:00:00Z");

    private UserAccount makeAccount(String loginId, UserRole role) {
        return new UserAccount(
                loginId,
                "$2a$12$fakehashfakehashfakehashfakehashfakehashfakehashfake",
                role,
                UserAccount.AccountStatus.ACTIVE,
                null,
                NOW
        );
    }

    @Test
    void createsActiveAssignment() {
        UserAccount admin = makeAccount("admin1", UserRole.ADMIN);
        UserAccount superAdmin = makeAccount("super1", UserRole.SUPER_ADMIN);

        AdminAssignment a = new AdminAssignment(
                admin,
                AdminScopeType.JURISDICTION,
                "NG/LA/IKEJA",
                superAdmin,
                "Assigned by Super Admin",
                NOW
        );

        assertTrue(a.isActive());
        assertEquals("NG/LA/IKEJA", a.getScopeValue());
        assertEquals(AdminScopeType.JURISDICTION, a.getScopeType());
    }

    @Test
    void rejectsNullAdmin() {
        UserAccount superAdmin = makeAccount("super1", UserRole.SUPER_ADMIN);
        assertThrows(IllegalArgumentException.class, () -> new AdminAssignment(
                null, AdminScopeType.OFFICE, "office-1", superAdmin, null, NOW));
    }

    @Test
    void rejectsBlankScopeValue() {
        UserAccount admin = makeAccount("admin1", UserRole.ADMIN);
        UserAccount superAdmin = makeAccount("super1", UserRole.SUPER_ADMIN);
        assertThrows(IllegalArgumentException.class, () -> new AdminAssignment(
                admin, AdminScopeType.OFFICE, "   ", superAdmin, null, NOW));
    }

    @Test
    void rejectsOversizedScopeValue() {
        UserAccount admin = makeAccount("admin1", UserRole.ADMIN);
        UserAccount superAdmin = makeAccount("super1", UserRole.SUPER_ADMIN);
        String tooLong = "x".repeat(201);
        assertThrows(IllegalArgumentException.class, () -> new AdminAssignment(
                admin, AdminScopeType.OFFICE, tooLong, superAdmin, null, NOW));
    }

    @Test
    void revokeDeactivates() {
        UserAccount admin = makeAccount("admin1", UserRole.ADMIN);
        UserAccount superAdmin = makeAccount("super1", UserRole.SUPER_ADMIN);
        AdminAssignment a = new AdminAssignment(
                admin, AdminScopeType.OFFICE, "office-1", superAdmin, null, NOW);

        Instant revokedAt = NOW.plusSeconds(3600);
        a.revoke(revokedAt);

        assertFalse(a.isActive());
        assertEquals(revokedAt, a.getRevokedAt());
    }

    @Test
    void revokeTwiceIsIllegal() {
        UserAccount admin = makeAccount("admin1", UserRole.ADMIN);
        UserAccount superAdmin = makeAccount("super1", UserRole.SUPER_ADMIN);
        AdminAssignment a = new AdminAssignment(
                admin, AdminScopeType.OFFICE, "office-1", superAdmin, null, NOW);
        a.revoke(NOW.plusSeconds(60));

        assertThrows(IllegalStateException.class,
                () -> a.revoke(NOW.plusSeconds(120)));
    }
}
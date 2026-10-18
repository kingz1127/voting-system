package com.votingapp.auth.repository;

import com.votingapp.auth.entity.AdminAssignment;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.AdminScopeType;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Integration test for AdminAssignmentRepository against a real PostgreSQL.
 * Verifies the partial unique index on active assignments.
 */
@Testcontainers
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AdminAssignmentRepositoryTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("auth")
                    .withUsername("voting")
                    .withPassword("voting");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private AdminAssignmentRepository assignments;

    @Autowired
    private UserAccountRepository accounts;

    private UserAccount persistAccount(String loginId, UserRole role) {
        return accounts.saveAndFlush(new UserAccount(
                loginId + "-" + UUID.randomUUID(),
                "$2a$12$fakefakefakefakefakefakefakefakefakefakefakefakefak",
                role,
                UserAccount.AccountStatus.ACTIVE,
                null,
                Instant.now()
        ));
    }

    @Test
    void savesAndFindsActiveAssignment() {
        UserAccount admin = persistAccount("admin", UserRole.ADMIN);
        UserAccount superAdmin = persistAccount("super", UserRole.SUPER_ADMIN);

        AdminAssignment a = assignments.saveAndFlush(new AdminAssignment(
                admin, AdminScopeType.JURISDICTION, "NG/LA",
                superAdmin, "test", Instant.now()));

        List<AdminAssignment> active = assignments
                .findByAdmin_IdAndRevokedAtIsNull(admin.getId());
        assertEquals(1, active.size());
        assertEquals(a.getId(), active.get(0).getId());
    }

    @Test
    void partialUniqueIndexBlocksDuplicateActive() {
        UserAccount admin = persistAccount("admin", UserRole.ADMIN);
        UserAccount superAdmin = persistAccount("super", UserRole.SUPER_ADMIN);

        Instant now = Instant.now();
        assignments.saveAndFlush(new AdminAssignment(
                admin, AdminScopeType.OFFICE, "office-1",
                superAdmin, null, now));

        // Same (admin, scope_type, scope_value) while first is active → violates
        // the partial unique index. Expected to throw DataIntegrityViolationException.
        assertThrows(DataIntegrityViolationException.class, () ->
                assignments.saveAndFlush(new AdminAssignment(
                        admin, AdminScopeType.OFFICE, "office-1",
                        superAdmin, null, now)));
    }

    @Test
    void allowsReassigningAfterRevoke() {
        UserAccount admin = persistAccount("admin", UserRole.ADMIN);
        UserAccount superAdmin = persistAccount("super", UserRole.SUPER_ADMIN);

        Instant now = Instant.now();
        AdminAssignment first = assignments.saveAndFlush(new AdminAssignment(
                admin, AdminScopeType.OFFICE, "office-1",
                superAdmin, null, now));
        first.revoke(now.plusSeconds(3600));
        assignments.saveAndFlush(first);

        // Now that the first is revoked, a new active grant for the same tuple
        // is allowed by the partial index.
        assignments.saveAndFlush(new AdminAssignment(
                admin, AdminScopeType.OFFICE, "office-1",
                superAdmin, "re-assigned", now.plusSeconds(7200)));

        List<AdminAssignment> all = assignments.findByAdmin_Id(admin.getId());
        assertEquals(2, all.size());
    }
}
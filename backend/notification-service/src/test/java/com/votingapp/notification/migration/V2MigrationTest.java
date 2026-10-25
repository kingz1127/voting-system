package com.votingapp.notification.migration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class V2MigrationTest {

    @Container
    static final PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void v2MigratesLegacyRows() throws Exception {
        // Apply only V1 (simulating the historical state).
        Flyway v1 = Flyway.configure()
                .dataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword())
                .target("1")
                .load();
        v1.migrate();

        // Insert rows with legacy statuses.
        try (Connection c = DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword())) {
            try (Statement s = c.createStatement()) {
                s.execute("INSERT INTO notification_log (id, recipient, type, channel, status, created_at) " +
                        "VALUES (gen_random_uuid(), 'a@b.c', 'OTP', 'EMAIL', 'QUEUED', now())");
                s.execute("INSERT INTO notification_log (id, recipient, type, channel, status, created_at) " +
                        "VALUES (gen_random_uuid(), 'a@b.c', 'OTP', 'EMAIL', 'SENT', now())");
                s.execute("INSERT INTO notification_log (id, recipient, type, channel, status, created_at) " +
                        "VALUES (gen_random_uuid(), 'a@b.c', 'OTP', 'EMAIL', 'FAILED', now())");
            }
        }

        // Apply V2.
        Flyway v2 = Flyway.configure()
                .dataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword())
                .load();
        v2.migrate();

        // Verify statuses migrated.
        try (Connection c = DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword());
             PreparedStatement ps = c.prepareStatement(
                     "SELECT status, attempt_count, max_attempts FROM notification_log ORDER BY created_at")) {
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals("PENDING", rs.getString(1));
                assertEquals(0, rs.getInt(2));
                assertEquals(5, rs.getInt(3));
                assertTrue(rs.next());
                assertEquals("ACCEPTED_BY_PROVIDER", rs.getString(1));
                assertEquals(1, rs.getInt(2));
                assertTrue(rs.next());
                assertEquals("FAILED", rs.getString(1));
                assertFalse(rs.next());
            }
        }
    }
}
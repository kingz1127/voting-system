package com.votingapp.auth.service;

import com.votingapp.auth.service.impl.DeviceSessionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class DeviceSessionServiceImplTest {

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
                    .withExposedPorts(6379);

    private LettuceConnectionFactory connectionFactory;
    private StringRedisTemplate template;
    private DeviceSessionServiceImpl service;
    private final Clock clock =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        RedisStandaloneConfiguration cfg = new RedisStandaloneConfiguration(
                redis.getHost(), redis.getMappedPort(6379));
        connectionFactory = new LettuceConnectionFactory(cfg);
        connectionFactory.afterPropertiesSet();
        template = new StringRedisTemplate(connectionFactory);
        template.afterPropertiesSet();

        // Flush between tests so they do not interfere.
        template.getConnectionFactory().getConnection().serverCommands().flushAll();

        service = new DeviceSessionServiceImpl(template, clock, Duration.ofDays(7));
    }

    @Test
    void createsSessionAndFindsIt() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = service.createSession(userId, "device-1", "hash-1", null, false);

        Optional<DeviceSessionService.SessionInfo> found = service.findSession(sessionId);
        assertTrue(found.isPresent());
        assertEquals(userId, found.get().userId());
        assertEquals("device-1", found.get().deviceId());
        assertEquals("hash-1", found.get().refreshTokenHash());
    }

    @Test
    void secondSessionWithoutForceFails() {
        UUID userId = UUID.randomUUID();
        UUID first = service.createSession(userId, "device-1", "hash-1", null, false);

        DeviceSessionService.ActiveSessionExistsException ex =
                assertThrows(DeviceSessionService.ActiveSessionExistsException.class,
                        () -> service.createSession(userId, "device-2", "hash-2", null, false));
        assertEquals(first, ex.getExistingSessionId());
    }

    @Test
    void secondSessionWithForceReplacesFirst() {
        UUID userId = UUID.randomUUID();
        UUID first = service.createSession(userId, "device-1", "hash-1", null, false);
        UUID second = service.createSession(userId, "device-2", "hash-2", null, true);

        assertTrue(service.findSession(first).isEmpty());
        assertTrue(service.findSession(second).isPresent());
        assertEquals(Optional.of(second), service.findActiveSessionIdForUser(userId));
    }

    @Test
    void rotateRefreshTokenUpdatesHash() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = service.createSession(userId, "device-1", "old-hash", null, false);

        service.rotateRefreshToken(sessionId, "new-hash");

        assertEquals("new-hash",
                service.findSession(sessionId).orElseThrow().refreshTokenHash());
    }

    @Test
    void deleteSessionRemovesFromIndex() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = service.createSession(userId, "device-1", "hash-1", null, false);
        service.deleteSession(sessionId);

        assertTrue(service.findSession(sessionId).isEmpty());
        assertTrue(service.findActiveSessionIdForUser(userId).isEmpty());
    }

    @Test
    void touchUpdatesLastSeen() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = service.createSession(userId, "device-1", "hash-1", null, false);
        long before = service.findSession(sessionId).orElseThrow().lastSeenAtEpochMs();

        // Advance real time a tiny amount so the millisecond value differs.
        try { Thread.sleep(5); } catch (InterruptedException ignored) {}
        service.touch(sessionId);

        long after = service.findSession(sessionId).orElseThrow().lastSeenAtEpochMs();
        assertTrue(after >= before);
    }

    // ---------- single-device rule (VOTER and SUPER_ADMIN) ----------

    @Test
    void voterOnASecondDeviceIsBlockedEvenWithForceLogout() {
        UUID userId = UUID.randomUUID();
        UUID first = service.createSession(userId, "device-1", "hash-1", null, false, "VOTER");

        DeviceSessionService.ActiveSessionExistsException ex =
                assertThrows(DeviceSessionService.ActiveSessionExistsException.class,
                        () -> service.createSession(userId, "device-2", "hash-2", null, true, "VOTER"));

        assertFalse(ex.isForceAllowed());
        assertEquals(first, ex.getExistingSessionId());
        assertTrue(ex.getRetryAfterSeconds() > 0);
        assertTrue(service.findSession(first).isPresent(), "the first device must stay signed in");
        assertEquals(Optional.of(first), service.findActiveSessionIdForUser(userId));
    }

    @Test
    void superAdminOnASecondDeviceIsBlockedEvenWithForceLogout() {
        UUID userId = UUID.randomUUID();
        service.createSession(userId, "device-1", "hash-1", null, false, "SUPER_ADMIN");

        DeviceSessionService.ActiveSessionExistsException ex =
                assertThrows(DeviceSessionService.ActiveSessionExistsException.class,
                        () -> service.createSession(userId, "device-2", "hash-2", null, true, "SUPER_ADMIN"));
        assertFalse(ex.isForceAllowed());
    }

    @Test
    void voterSigningInAgainFromTheSameDeviceReplacesTheSession() {
        UUID userId = UUID.randomUUID();
        UUID first = service.createSession(userId, "device-1", "hash-1", null, false, "VOTER");
        UUID second = service.createSession(userId, "device-1", "hash-2", null, false, "VOTER");

        assertTrue(service.findSession(first).isEmpty());
        assertTrue(service.findSession(second).isPresent());
    }

    @Test
    void voterSessionIdleBeyondTheActiveWindowNoLongerBlocksANewDevice() {
        UUID userId = UUID.randomUUID();
        UUID first = service.createSession(userId, "device-1", "hash-1", null, false, "VOTER");

        // Same Redis, two hours later: the first session has been idle longer than the 1h window.
        Clock later = Clock.fixed(Instant.parse("2027-01-01T02:00:00Z"), ZoneOffset.UTC);
        DeviceSessionServiceImpl laterService = new DeviceSessionServiceImpl(template, later, Duration.ofDays(7));

        UUID second = laterService.createSession(userId, "device-2", "hash-2", null, false, "VOTER");

        assertTrue(laterService.findSession(first).isEmpty());
        assertTrue(laterService.findSession(second).isPresent());
    }

    @Test
    void adminKeepsTheForceLogoutBehaviour() {
        UUID userId = UUID.randomUUID();
        UUID first = service.createSession(userId, "device-1", "hash-1", null, false, "ADMIN");

        DeviceSessionService.ActiveSessionExistsException ex =
                assertThrows(DeviceSessionService.ActiveSessionExistsException.class,
                        () -> service.createSession(userId, "device-2", "hash-2", null, false, "ADMIN"));
        assertTrue(ex.isForceAllowed());

        UUID second = service.createSession(userId, "device-2", "hash-2", null, true, "ADMIN");
        assertTrue(service.findSession(first).isEmpty());
        assertTrue(service.findSession(second).isPresent());
    }
}

package com.votingapp.auth.security;

import com.votingapp.auth.config.JwtProperties;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for JwtService.
 *
 * <p>PR 3a added an {@link org.springframework.core.env.Environment} constructor
 * argument so that the service can refuse to start without
 * {@code JWT_SIGNING_KEY} outside the {@code dev} profile. These tests pass a
 * {@link MockEnvironment} so the existing behaviour (issue/validate tokens)
 * still works without needing a Spring context.
 *
 * <p>Tests that rely on a real configured secret use an empty
 * MockEnvironment — the profile is irrelevant when the secret is set.
 *
 * <p>Tests that rely on the ephemeral-fallback behaviour must activate the
 * {@code dev} profile explicitly; the fallback is only available there.
 */
class JwtServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2027-01-01T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
    private static final String SECRET = "0123456789abcdef0123456789abcdef"; // 32 bytes

    /**
     * Environment suitable for tests that provide a real secret. The
     * profile doesn't matter when a secret is set — no fallback is used.
     */
    private static MockEnvironment emptyEnv() {
        return new MockEnvironment();
    }

    /**
     * Environment that activates the dev profile, needed by tests that
     * rely on the ephemeral-key fallback (i.e., no secret configured).
     */
    private static MockEnvironment devEnv() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");
        return env;
    }

    private JwtService newService() {
        JwtProperties props = new JwtProperties(
                SECRET,
                "votingapp-auth",
                Duration.ofMinutes(15),
                Duration.ofDays(7)
        );
        return new JwtService(props, CLOCK, emptyEnv());
    }

    @Test
    void issuesAndValidatesToken() {
        JwtService svc = newService();
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();

        String token = svc.issueAccessToken(userId, UserRole.VOTER, sessionId);
        assertNotNull(token);

        JwtService.ValidatedToken result = svc.validate(token);
        assertEquals(userId, result.userId());
        assertEquals(UserRole.VOTER, result.role());
        assertEquals(sessionId, result.sessionId());
        assertEquals(FIXED_NOW.plus(Duration.ofMinutes(15)), result.expiresAt());
    }

    @Test
    void rejectsTokenSignedWithDifferentKey() {
        JwtService issuer = newService();
        UUID uid = UUID.randomUUID();
        UUID sid = UUID.randomUUID();
        String token = issuer.issueAccessToken(uid, UserRole.ADMIN, sid);

        JwtProperties other = new JwtProperties(
                "abcdef0123456789abcdef0123456789", // different 32-byte key
                "votingapp-auth",
                Duration.ofMinutes(15),
                Duration.ofDays(7)
        );
        JwtService otherSvc = new JwtService(other, CLOCK, emptyEnv());

        assertThrows(JwtValidationException.class, () -> otherSvc.validate(token));
    }

    @Test
    void rejectsExpiredToken() {
        JwtService issuer = newService();
        String token = issuer.issueAccessToken(UUID.randomUUID(), UserRole.VOTER, UUID.randomUUID());

        // Move the clock 20 minutes forward (access TTL is 15 min).
        Clock laterClock = Clock.fixed(FIXED_NOW.plus(Duration.ofMinutes(20)), ZoneOffset.UTC);
        JwtProperties props = new JwtProperties(
                SECRET, "votingapp-auth",
                Duration.ofMinutes(15), Duration.ofDays(7));
        JwtService verifier = new JwtService(props, laterClock, emptyEnv());

        assertThrows(JwtValidationException.class, () -> verifier.validate(token));
    }

    @Test
    void rejectsMalformedToken() {
        JwtService svc = newService();
        assertThrows(JwtValidationException.class, () -> svc.validate("not.a.token"));
    }

    @Test
    void rejectsBlankToken() {
        JwtService svc = newService();
        assertThrows(JwtValidationException.class, () -> svc.validate(""));
        assertThrows(JwtValidationException.class, () -> svc.validate(null));
    }

    @Test
    void rejectsTamperedPayload() {
        JwtService svc = newService();
        String token = svc.issueAccessToken(UUID.randomUUID(), UserRole.VOTER, UUID.randomUUID());
        // Flip one character in the payload segment to corrupt the signature check.
        String tampered = token.substring(0, token.length() - 2) + "AA";
        assertThrows(JwtValidationException.class, () -> svc.validate(tampered));
    }

    @Test
    void rejectsShortConfiguredSecret() {
        JwtProperties bad = new JwtProperties(
                "too-short", "votingapp-auth",
                Duration.ofMinutes(15), Duration.ofDays(7));
        assertThrows(IllegalStateException.class, () -> new JwtService(bad, CLOCK, emptyEnv()));
    }

    // ─────────────────────────────────────────────────────────
    // PR 3a: profile-based secret requirement
    // ─────────────────────────────────────────────────────────

    @Test
    void refusesToStartWithoutSecretOutsideDevProfile() {
        JwtProperties noSecret = new JwtProperties(
                null, "votingapp-auth",
                Duration.ofMinutes(15), Duration.ofDays(7));
        // Empty environment = no active profiles = not dev.
        assertThrows(IllegalStateException.class,
                () -> new JwtService(noSecret, CLOCK, emptyEnv()));
    }

    @Test
    void startsWithEphemeralKeyInDevProfile() {
        JwtProperties noSecret = new JwtProperties(
                null, "votingapp-auth",
                Duration.ofMinutes(15), Duration.ofDays(7));
        // Should not throw — dev profile allows the ephemeral fallback.
        JwtService svc = new JwtService(noSecret, CLOCK, devEnv());
        assertNotNull(svc);
    }

    @Test
    void startsWithSecretInAnyProfile() {
        // Already covered by the other tests, but keep this explicit.
        JwtService svc = newService();
        assertNotNull(svc);
    }
}
package com.votingapp.auth.security;

import com.votingapp.auth.config.JwtProperties;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2027-01-01T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
    private static final String SECRET = "0123456789abcdef0123456789abcdef"; // 32 bytes

    private JwtService newService() {
        JwtProperties props = new JwtProperties(
                SECRET,
                "votingapp-auth",
                Duration.ofMinutes(15),
                Duration.ofDays(7)
        );
        return new JwtService(props, CLOCK);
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
        JwtService otherSvc = new JwtService(other, CLOCK);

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
        JwtService verifier = new JwtService(props, laterClock);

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
        assertThrows(IllegalStateException.class, () -> new JwtService(bad, CLOCK));
    }
}
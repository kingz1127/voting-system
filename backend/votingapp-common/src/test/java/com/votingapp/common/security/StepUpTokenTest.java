package com.votingapp.common.security;

import com.votingapp.common.security.StepUpToken.Claims;
import com.votingapp.common.security.StepUpToken.InvalidTokenException;
import com.votingapp.common.security.StepUpToken.Reason;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StepUpTokenTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef-stepup-secret";
    private static final Instant NOW = Instant.parse("2027-02-20T10:00:00Z");
    private static final String ACTION = StepUpToken.ACTION_ELECTION_FORCE_CLOSE;

    private final StepUpToken tokens = new StepUpToken(SECRET);
    private final UUID user = UUID.randomUUID();
    private final UUID election = UUID.randomUUID();

    private String token() {
        return tokens.issue(user, ACTION, election, NOW, Duration.ofMinutes(2));
    }

    @Test
    void roundTripKeepsEveryClaim() throws Exception {
        Claims c = tokens.verify(token(), NOW.plusSeconds(30));
        assertEquals(user, c.userId());
        assertEquals(ACTION, c.action());
        assertEquals(election, c.resourceId());
        assertEquals(NOW.plus(Duration.ofMinutes(2)), c.expiresAt());
        assertTrue(StepUpToken.matches(c, user, ACTION, election));
    }

    @Test
    void isBoundToTheUserTheActionAndTheElection() throws Exception {
        Claims c = tokens.verify(token(), NOW);
        assertFalse(StepUpToken.matches(c, UUID.randomUUID(), ACTION, election), "another user");
        assertFalse(StepUpToken.matches(c, user, "SOMETHING_ELSE", election), "another action");
        assertFalse(StepUpToken.matches(c, user, ACTION, UUID.randomUUID()), "another election");
    }

    @Test
    void expiresAfterTheTtl() throws Exception {
        tokens.verify(token(), NOW.plusSeconds(119));
        assertEquals(Reason.EXPIRED, assertThrows(InvalidTokenException.class, () -> tokens.verify(token(), NOW.plusSeconds(120))).reason());
    }

    @Test
    void tamperingAndForeignSecretsAreRejected() {
        String[] p = token().split("\\.");
        String forged = tokens.issue(UUID.randomUUID(), ACTION, election, NOW, Duration.ofMinutes(2)).split("\\.")[1];
        assertEquals(Reason.BAD_SIGNATURE,
                assertThrows(InvalidTokenException.class, () -> tokens.verify(p[0] + "." + forged + "." + p[2], NOW)).reason());
        String other = new StepUpToken("another-secret-another-secret-another-secret").issue(user, ACTION, election, NOW, Duration.ofMinutes(2));
        assertEquals(Reason.BAD_SIGNATURE, assertThrows(InvalidTokenException.class, () -> tokens.verify(other, NOW)).reason());
    }

    @Test
    void aGeoPassOrAnyOtherTokenIsNotAStepUpToken() {
        for (String bad : new String[]{null, "", "abc", "v1.a.b", "su1.a", "su1.a.b.c", "su1.a.@@@"}) {
            assertEquals(Reason.MALFORMED, assertThrows(InvalidTokenException.class, () -> tokens.verify(bad, NOW)).reason(), String.valueOf(bad));
        }
    }

    @Test
    void refusesWeakSecretsAndBadInput() {
        assertThrows(IllegalArgumentException.class, () -> new StepUpToken("short"));
        assertThrows(IllegalArgumentException.class, () -> new StepUpToken(null));
        assertThrows(IllegalArgumentException.class, () -> tokens.issue(user, "bad|action", election, NOW, Duration.ofMinutes(1)));
        assertThrows(IllegalArgumentException.class, () -> tokens.issue(user, "lowercase", election, NOW, Duration.ofMinutes(1)));
        assertThrows(IllegalArgumentException.class, () -> tokens.issue(user, ACTION, election, NOW, Duration.ZERO));
    }
}

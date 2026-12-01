package com.votingapp.election.security;

import com.votingapp.common.security.StepUpToken;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StepUpGateTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef-stepup-secret";
    private static final Instant NOW = Instant.parse("2027-02-20T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String ACTION = StepUpToken.ACTION_ELECTION_FORCE_CLOSE;

    private final UUID superAdmin = UUID.randomUUID();
    private final UUID election = UUID.randomUUID();
    private final StepUpGate gate = new StepUpGate(true, SECRET, CLOCK);

    private static String token(UUID user, String action, UUID resource, Instant issuedAt) {
        return new StepUpToken(SECRET).issue(user, action, resource, issuedAt, Duration.ofMinutes(2));
    }

    private int statusOf(String token, UUID user, UUID cycle) {
        return assertThrows(ResponseStatusException.class, () -> gate.requireForForceClose(token, user, cycle))
                .getStatusCode().value();
    }

    @Test
    void whenNotEnforcedNothingIsRequired_theOriginalBehaviour() {
        StepUpGate off = new StepUpGate(false, "", CLOCK);
        assertFalse(off.enforced());
        off.requireForForceClose(null, superAdmin, election); // must not throw
    }

    @Test
    void enforcementRefusesToStartWithoutASecret() {
        assertThrows(IllegalStateException.class, () -> new StepUpGate(true, "", CLOCK));
        assertThrows(IllegalStateException.class, () -> new StepUpGate(true, "short", CLOCK));
        assertThrows(IllegalStateException.class, () -> new StepUpGate(true, null, CLOCK));
    }

    @Test
    void aFreshTokenForThisUserAndElectionIsAccepted() {
        assertTrue(gate.enforced());
        gate.requireForForceClose(token(superAdmin, ACTION, election, NOW.minusSeconds(30)), superAdmin, election);
    }

    @Test
    void missingTokenIsRefused() {
        assertEquals(403, statusOf(null, superAdmin, election));
        assertEquals(403, statusOf("   ", superAdmin, election));
    }

    @Test
    void aTokenCannotBeUsedForAnotherElectionAnotherUserOrAnotherAction() {
        String t = token(superAdmin, ACTION, election, NOW);
        assertEquals(403, statusOf(t, superAdmin, UUID.randomUUID()), "another election");
        assertEquals(403, statusOf(t, UUID.randomUUID(), election), "another user (stolen token)");
        assertEquals(403, statusOf(token(superAdmin, "SOME_OTHER_ACTION", election, NOW), superAdmin, election), "another action");
    }

    @Test
    void expiredForgedAndGarbageTokensAreRefused() {
        assertEquals(403, statusOf(token(superAdmin, ACTION, election, NOW.minusSeconds(121)), superAdmin, election), "expired");
        String forged = new StepUpToken("another-secret-another-secret-another-secret").issue(superAdmin, ACTION, election, NOW, Duration.ofMinutes(2));
        assertEquals(403, statusOf(forged, superAdmin, election), "signed with another secret");
        assertEquals(403, statusOf("not-a-token", superAdmin, election), "garbage");
    }
}

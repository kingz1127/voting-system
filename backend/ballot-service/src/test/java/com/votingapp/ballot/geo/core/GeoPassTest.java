package com.votingapp.ballot.geo.core;

import com.votingapp.ballot.geo.core.GeoPass.Claims;
import com.votingapp.ballot.geo.core.GeoPass.InvalidPassException;
import com.votingapp.ballot.geo.core.GeoPass.Reason;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GeoPassTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef-test-secret";
    private static final Instant NOW = Instant.parse("2027-02-20T10:00:00Z");

    private final GeoPass pass = new GeoPass(SECRET);
    private final UUID user = UUID.randomUUID();
    private final UUID cycle = UUID.randomUUID();

    private String token() {
        return pass.issue(new Claims(user, cycle, "LGA", NOW, NOW.plusSeconds(300)));
    }

    @Test
    void roundTripKeepsEveryClaim() throws Exception {
        Claims c = pass.verify(token(), NOW.plusSeconds(60));
        assertEquals(user, c.userId());
        assertEquals(cycle, c.cycleId());
        assertEquals("LGA", c.level());
        assertEquals(NOW, c.issuedAt());
        assertEquals(NOW.plusSeconds(300), c.expiresAt());
    }

    @Test
    void expiresAtTheStatedInstant() throws Exception {
        pass.verify(token(), NOW.plusSeconds(299));
        InvalidPassException e = assertThrows(InvalidPassException.class, () -> pass.verify(token(), NOW.plusSeconds(300)));
        assertEquals(Reason.EXPIRED, e.reason());
    }

    @Test
    void anyTamperingBreaksTheSignature() {
        String[] parts = token().split("\\.");
        // swap in a payload that claims another voter, keep the old signature
        String forged = new GeoPass(SECRET).issue(new Claims(UUID.randomUUID(), cycle, "LGA", NOW, NOW.plusSeconds(300))).split("\\.")[1];
        InvalidPassException e1 = assertThrows(InvalidPassException.class,
                () -> pass.verify(parts[0] + "." + forged + "." + parts[2], NOW));
        assertEquals(Reason.BAD_SIGNATURE, e1.reason());

        InvalidPassException e2 = assertThrows(InvalidPassException.class,
                () -> pass.verify(parts[0] + "." + parts[1] + "." + parts[2].substring(1) + "A", NOW));
        assertEquals(Reason.BAD_SIGNATURE, e2.reason());
    }

    @Test
    void aPassSignedWithAnotherSecretIsRejected() {
        String other = new GeoPass("another-secret-another-secret-another-secret").issue(
                new Claims(user, cycle, "LGA", NOW, NOW.plusSeconds(300)));
        assertEquals(Reason.BAD_SIGNATURE, assertThrows(InvalidPassException.class, () -> pass.verify(other, NOW)).reason());
    }

    @Test
    void malformedInputIsRejected() {
        for (String bad : new String[]{null, "", "abc", "v2.a.b", "v1.a", "v1.a.b.c", "v1.a.@@@"}) {
            InvalidPassException e = assertThrows(InvalidPassException.class, () -> pass.verify(bad, NOW));
            assertEquals(Reason.MALFORMED, e.reason(), String.valueOf(bad));
        }
    }

    @Test
    void shortSecretsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new GeoPass("too-short"));
        assertThrows(IllegalArgumentException.class, () -> new GeoPass(null));
    }
}

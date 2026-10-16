package com.votingapp.common.events;

import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoteCastEventTest {

    @Test
    void constructsWithValidFields() {
        VoteCastEvent e = new VoteCastEvent(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "opaque-ciphertext",
                Instant.now()
        );
        assertNotNull(e.ballotToken());
        assertEquals("opaque-ciphertext", e.encryptedChoice());
    }

    @Test
    void rejectsBlankChoice() {
        assertThrows(IllegalArgumentException.class, () -> new VoteCastEvent(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "   ",
                Instant.now()
        ));
    }

    @Test
    void rejectsNullBallotToken() {
        assertThrows(NullPointerException.class, () -> new VoteCastEvent(
                null,
                UUID.randomUUID(),
                UUID.randomUUID(),
                "x",
                Instant.now()
        ));
    }

    /**
     * Architecture guard: this test fails the build if anyone later adds a
     * voterId / deviceId / appIdentityNumber field to the event. That would
     * break vote-to-voter unlinkability and is forbidden by the threat model.
     */
    @Test
    void mustNotContainIdentityLinkingFields() {
        Set<String> forbidden = Set.of(
                "voterId", "voter_id",
                "deviceId", "device_id",
                "appIdentityNumber", "app_identity_number",
                "userId", "user_id",
                "ipAddress", "ip_address",
                "voterEmail", "voter_email"
        );
        Set<String> actual = Arrays.stream(VoteCastEvent.class.getRecordComponents())
                .map(RecordComponent::getName)
                .collect(Collectors.toSet());

        Set<String> intersection = actual.stream()
                .filter(forbidden::contains)
                .collect(Collectors.toSet());

        assertTrue(intersection.isEmpty(),
                "VoteCastEvent must not contain identity-linking fields, found: " + intersection);
    }
}
package com.votingapp.common.events;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Payload of the `vote.cast` topic. Produced by Ballot Service, consumed
 * only by Tally Service.
 *
 * SECURITY CONTRACT (do not relax without an ADR and a security review):
 *
 *   - This record MUST NOT contain voterId, appIdentityNumber, deviceId,
 *     IP address, or any field that can re-link a ballot to a voter.
 *   - `ballotToken` is a random UUID chosen by Ballot Service, unrelated to
 *     voter identity. The mapping ballotToken -> voterId lives ONLY in
 *     Ballot Service's `ballot_token_map` table and is never published.
 *   - `encryptedChoice` is opaque ciphertext. Key custody and rotation are
 *     documented separately. AES alone does not make a vote unlinkable to
 *     an operator who holds the key; that is a documented limitation.
 *   - This event MUST NOT be consumed by Notification or Audit Service.
 *
 * Schema history:
 *   v1 — initial definition. Field was named `electionId`.
 *   v2 — renamed `electionId` to `electionCycleId` to match the domain
 *        model in ElectionCycle, Office, Vote, TallyEntry.
 */
public record VoteCastEvent(
        UUID ballotToken,
        UUID electionCycleId,
        UUID officeId,
        String encryptedChoice,
        Instant castAt
) {

    public VoteCastEvent {
        Objects.requireNonNull(ballotToken, "ballotToken");
        Objects.requireNonNull(electionCycleId, "electionCycleId");
        Objects.requireNonNull(officeId, "officeId");
        Objects.requireNonNull(encryptedChoice, "encryptedChoice");
        Objects.requireNonNull(castAt, "castAt");
        if (encryptedChoice.isBlank()) {
            throw new IllegalArgumentException("encryptedChoice must not be blank");
        }
    }
}
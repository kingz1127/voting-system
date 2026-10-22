package com.votingapp.common.events;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Payload of the `tally.updated` topic. Produced by Tally Service after each
 * accepted vote. Consumed by Live Results Service.
 *
 * SECURITY CONTRACT: this event carries ONLY aggregate counts. It does NOT
 * contain ballot_token, voter_id, or any individual vote record. An aggregate
 * per candidate is the only information transmitted.
 *
 * schema history:
 *   v1 — initial definition.
 */
public record TallyUpdatedEvent(
        UUID electionCycleId,
        UUID officeId,
        List<CandidateCount> candidates,
        String chainHash,
        Instant updatedAt,
        boolean resultsPubliclyVisible
) {
    public TallyUpdatedEvent {
        Objects.requireNonNull(electionCycleId, "electionCycleId");
        Objects.requireNonNull(officeId, "officeId");
        Objects.requireNonNull(candidates, "candidates");
        Objects.requireNonNull(chainHash, "chainHash");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    public record CandidateCount(UUID candidateId, long count) {}
}
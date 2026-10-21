package com.votingapp.tally.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response for GET /tally/{officeId}/export.
 *
 * Contains the full hash-chained tally history for independent verification.
 * An external verifier can walk the chain, recompute each hash from the
 * documented canonical serialization, and detect any tampering.
 *
 * Does NOT contain any voter identity or ballot_token. The chain itself
 * records only (election_cycle, office, candidate, aggregate_count,
 * previous_hash, current_hash, sequence). No link to a voter exists.
 */
public record TallyChainExportResponse(
        UUID electionCycleId,
        UUID officeId,
        List<ChainEntry> entries,
        Instant exportedAt
) {
    public record ChainEntry(
            long sequenceNumber,
            UUID candidateId,
            long aggregateCount,
            String previousHash,
            String currentHash,
            Instant updatedAt
    ) {}
}
package com.votingapp.tally.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response for GET /tally/{officeId}.
 *
 * Contains the current aggregate count per candidate. Does NOT contain any
 * voter identity, any ballot_token, or any way to link a vote to a person.
 */
public record TallyResponse(
        UUID electionCycleId,
        UUID officeId,
        List<CandidateTally> candidates,
        Instant generatedAt
) {
    public record CandidateTally(UUID candidateId, long count) {}
}
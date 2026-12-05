package com.votingapp.ballot.service;

import java.util.UUID;

/**
 * The atomic vote-casting flow. This is the most security-critical method
 * in the entire system.
 *
 * Flow (all in one @Transactional method):
 *   1. Fetch voter's registered jurisdiction (via voter-service).
 *   2. Verify voter is APPROVED.
 *   3. Fetch office (via election-service or cached).
 *   4. Verify voter is eligible for the office.
 *   5. Check hasVoted — if already voted, and idempotency key matches, return the same result; otherwise throw AlreadyVotedException.
 *   6. Generate a random ballot_token.
 *   7. Encrypt the candidate_id.
 *   8. Insert votes row.
 *   9. Insert voter_ballot_status row.
 *  10. Insert vote_outbox row (with vote.cast event JSON).
 *  -- Commit --
 *  The OutboxPublisher (separate scheduled job) later publishes to Kafka.
 *
 * Failure modes:
 *   - If any step fails, the whole transaction rolls back. No partial state.
 *   - If the DB unique constraint on voter_ballot_status fires (concurrent
 *     double vote), the exception is caught and translated to AlreadyVotedException.
 *   - If voter-service or election-service is unreachable, the whole flow
 *     fails; we return 503.
 */
public interface VoteCastingService {

    VoteCastResult castVote(UUID voterId,
                            UUID electionCycleId,
                            UUID officeId,
                            UUID candidateId,
                            UUID clientIdempotencyKey, // nullable
                            String facialMatchToken);   // required — facial cross-check token

    record VoteCastResult(
            UUID ballotToken,
            java.time.Instant castAt
    ) {}

    class AlreadyVotedException extends RuntimeException {
        public AlreadyVotedException(String message) { super(message); }
    }

    class NotEligibleException extends RuntimeException {
        public NotEligibleException(String message) { super(message); }
    }
}
package com.votingapp.tally.service;

import com.votingapp.common.events.VoteCastEvent;

import java.util.UUID;

/**
 * Processes a single vote.cast event and updates the tally.
 *
 * Idempotency (D12): before processing, checks processed_ballots for the
 * event's ballot_token. If it exists, the event is a duplicate and is
 * ignored (returns false). If not, the token is inserted and the tally
 * is updated. Both happen in a single transaction.
 *
 * The event's encryptedChoice is decrypted to a candidate_id. The
 * candidate_id becomes part of the tally_entry row. The ballot_token
 * and voter identity are NOT stored in tally_entry — tally never knows
 * which voter cast a vote.
 *
 * Returns true if the vote was counted, false if it was a duplicate.
 */
public interface TallyAggregationService {

    /**
     * @return true if the vote was counted (first time), false if duplicate.
     * @throws com.votingapp.tally.service.VoteDecryptionService.VoteDecryptionException
     *         if the encrypted choice cannot be decrypted.
     */
    boolean processVote(VoteCastEvent event);

    /**
     * Compute the current tally for an office, grouped by candidate.
     * Returns the most recent tally_entry for each candidate.
     */
    TallySnapshot getTally(UUID electionCycleId, UUID officeId);

    record TallySnapshot(
            UUID electionCycleId,
            UUID officeId,
            java.util.List<CandidateTally> candidates
    ) {}

    record CandidateTally(UUID candidateId, long count) {}
}
package com.votingapp.voter.service;

import com.votingapp.common.enums.NigerianState;

/**
 * Aggregate turnout statistics for the public dashboard.
 *
 * Per decision D7=A: any authenticated user can query these stats. Per-ADMIN
 * scoping is deferred to Batch 9 when the gateway can inject scope.
 *
 * `votedCount` is 0 for all responses in Batch 5. It becomes meaningful in
 * Batch 6 when `VoterBallotStatus` is added and populated by the vote-casting
 * path. The field exists in the response shape now so that clients see it
 * consistently (with `0`), and so the DTO does not need to change in Batch 6.
 */
public interface TurnoutAggregationService {

    /**
     * Turnout statistics for a whole state, or for a specific LGA within a state.
     *
     * @param state required
     * @param lga   optional; if provided, narrows the scope
     */
    TurnoutStats getStats(NigerianState state, String lga);

    record TurnoutStats(
            NigerianState state,
            String lga,           // null if querying the whole state
            long registeredCount,
            long approvedCount,
            long votedCount       // always 0 in Batch 5 (see interface doc)
    ) {}
}
package com.votingapp.tally.client;

import java.util.UUID;

public interface ElectionServiceClient {
    /**
     * Whether the given election cycle is CLOSED. Used by the results
     * visibility policy — results are only publicly visible after closure.
     */
    boolean isElectionClosed(UUID electionCycleId);

    class ElectionServiceUnavailableException extends RuntimeException {
        public ElectionServiceUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
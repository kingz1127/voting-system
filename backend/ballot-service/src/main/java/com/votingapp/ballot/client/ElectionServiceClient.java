package com.votingapp.ballot.client;

import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;

import java.util.List;
import java.util.UUID;

public interface ElectionServiceClient {

    /**
     * Fetch all offices in the given election cycle. Used by
     * BallotGenerationService to filter by voter jurisdiction.
     */
    List<OfficeSnapshot> getOfficesByElectionCycle(UUID electionCycleId);

    record OfficeSnapshot(
            UUID officeId,
            UUID electionCycleId,
            OfficeType type,
            JurisdictionLevel jurisdictionLevel,
            String jurisdictionValue
    ) {}

    class ElectionServiceUnavailableException extends RuntimeException {
        public ElectionServiceUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
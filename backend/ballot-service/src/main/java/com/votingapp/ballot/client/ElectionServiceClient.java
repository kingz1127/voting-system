package com.votingapp.ballot.client;

import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;

import java.util.List;
import java.util.UUID;

public interface ElectionServiceClient {

    List<OfficeSnapshot> getOfficesByElectionCycle(UUID electionCycleId);

    List<CandidateSnapshot> getCandidatesByOffice(UUID officeId);

    record OfficeSnapshot(
            UUID officeId,
            UUID electionCycleId,
            OfficeType type,
            JurisdictionLevel jurisdictionLevel,
            String jurisdictionValue
    ) {}

    record CandidateSnapshot(
            UUID id,
            String name,
            UUID partyId,
            String status
    ) {}

    class ElectionServiceUnavailableException extends RuntimeException {
        public ElectionServiceUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
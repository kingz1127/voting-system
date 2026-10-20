package com.votingapp.ballot.service;

import com.votingapp.common.enums.OfficeType;

import java.util.List;
import java.util.UUID;

public interface BallotGenerationService {

    /**
     * Build the current voter's ballot for the given election cycle.
     * Returns only offices they are eligible for, with the list of approved
     * candidates for each. Also indicates whether they have already voted
     * for each office.
     */
    BallotResponse getBallot(UUID voterId, UUID electionCycleId);

    record BallotResponse(
            UUID electionCycleId,
            List<OfficeOnBallot> offices
    ) {}

    record OfficeOnBallot(
            UUID officeId,
            OfficeType officeType,
            String jurisdictionValue,
            boolean hasVoted,
            List<CandidateOnBallot> candidates
    ) {}

    record CandidateOnBallot(
            UUID candidateId,
            String name,
            UUID partyId
    ) {}
}
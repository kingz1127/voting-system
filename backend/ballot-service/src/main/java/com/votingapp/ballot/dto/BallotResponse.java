package com.votingapp.ballot.dto;

import com.votingapp.common.enums.OfficeType;

import java.util.List;
import java.util.UUID;

public record BallotResponse(
        UUID electionCycleId,
        List<OfficeOnBallot> offices
) {
    public record OfficeOnBallot(
            UUID officeId,
            OfficeType officeType,
            String jurisdictionValue,
            boolean hasVoted,
            List<CandidateOnBallot> candidates
    ) {}

    public record CandidateOnBallot(
            UUID candidateId,
            String name,
            UUID partyId
    ) {}
}
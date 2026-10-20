package com.votingapp.ballot.service.impl;

import com.votingapp.ballot.client.ElectionServiceClient;
import com.votingapp.ballot.client.VoterServiceClient;
import com.votingapp.ballot.entity.VoterBallotStatus;
import com.votingapp.ballot.repository.VoterBallotStatusRepository;
import com.votingapp.ballot.service.BallotGenerationService;
import com.votingapp.ballot.service.EligibilityCheckService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class BallotGenerationServiceImpl implements BallotGenerationService {

    private final VoterServiceClient voterClient;
    private final ElectionServiceClient electionClient;
    private final EligibilityCheckService eligibility;
    private final VoterBallotStatusRepository statusRepo;
    // For now, we do not fetch candidates per office — Batch 6.3 adds
    // CandidateServiceClient. For Batch 6.2, candidates are empty lists.

    public BallotGenerationServiceImpl(VoterServiceClient voterClient,
                                       ElectionServiceClient electionClient,
                                       EligibilityCheckService eligibility,
                                       VoterBallotStatusRepository statusRepo) {
        this.voterClient = voterClient;
        this.electionClient = electionClient;
        this.eligibility = eligibility;
        this.statusRepo = statusRepo;
    }

    @Override
    @Transactional(readOnly = true)
    public BallotResponse getBallot(UUID voterId, UUID electionCycleId) {
        VoterServiceClient.VoterProfileSnapshot voter = voterClient.getMyProfile(voterId);
        if (voter == null) {
            throw new IllegalArgumentException("No voter profile exists for this user");
        }
        if (!"APPROVED".equals(voter.verificationStatus())) {
            throw new IllegalStateException(
                    "Voter profile is not verified. Complete identity verification first.");
        }

        List<ElectionServiceClient.OfficeSnapshot> offices =
                electionClient.getOfficesByElectionCycle(electionCycleId);

        List<UUID> votedOfficeIds = statusRepo
                .findByVoterIdAndElectionCycleId(voterId, electionCycleId)
                .stream()
                .map(VoterBallotStatus::getOfficeId)
                .toList();

        List<OfficeOnBallot> eligible = offices.stream()
                .filter(o -> eligibility.isEligible(voter, o))
                .map(o -> new OfficeOnBallot(
                        o.officeId(),
                        o.type(),
                        o.jurisdictionValue(),
                        votedOfficeIds.contains(o.officeId()),
                        List.of())) // candidates deferred to Batch 6.3
                .toList();

        return new BallotResponse(electionCycleId, eligible);
    }
}
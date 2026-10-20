package com.votingapp.ballot.repository;

import com.votingapp.ballot.entity.VoterBallotStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VoterBallotStatusRepository extends JpaRepository<VoterBallotStatus, UUID> {

    Optional<VoterBallotStatus> findByVoterIdAndElectionCycleIdAndOfficeId(
            UUID voterId, UUID electionCycleId, UUID officeId);

    List<VoterBallotStatus> findByVoterIdAndElectionCycleId(
            UUID voterId, UUID electionCycleId);
}
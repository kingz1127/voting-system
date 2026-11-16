package com.votingapp.ballot.repository;

import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.Query;

import org.springframework.data.jpa.repository.Modifying;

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

    /** Force-close wipe: removes the "has voted" marks of the cycle too. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM VoterBallotStatus s WHERE s.electionCycleId = :cycleId")
    int deleteAllByElectionCycle(@Param("cycleId") UUID cycleId);
}

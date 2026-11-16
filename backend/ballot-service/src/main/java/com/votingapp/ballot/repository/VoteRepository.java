package com.votingapp.ballot.repository;

import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.Query;

import org.springframework.data.jpa.repository.Modifying;

import com.votingapp.ballot.entity.Vote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VoteRepository extends JpaRepository<Vote, UUID> {
    Optional<Vote> findByBallotToken(UUID ballotToken);

    /** Force-close wipe. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Vote v WHERE v.electionCycleId = :cycleId")
    int deleteAllByElectionCycle(@Param("cycleId") UUID cycleId);
}

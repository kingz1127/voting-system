package com.votingapp.ballot.repository;

import com.votingapp.ballot.entity.Vote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VoteRepository extends JpaRepository<Vote, UUID> {
    Optional<Vote> findByBallotToken(UUID ballotToken);
}
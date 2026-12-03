package com.votingapp.tally.repository;

import com.votingapp.tally.entity.ProcessedBallot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProcessedBallotRepository
        extends JpaRepository<ProcessedBallot, UUID>, ProcessedBallotRepositoryCustom {

    boolean existsByBallotToken(UUID ballotToken);
}

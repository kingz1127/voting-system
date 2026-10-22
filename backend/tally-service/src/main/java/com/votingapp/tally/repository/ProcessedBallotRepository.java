package com.votingapp.tally.repository;

import com.votingapp.tally.entity.ProcessedBallot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface ProcessedBallotRepository extends JpaRepository<ProcessedBallot, UUID> {

    boolean existsByBallotToken(UUID ballotToken);

    /**
     * Atomically insert a processed_ballots row if it does not already exist.
     *
     * Uses PostgreSQL's `INSERT ... ON CONFLICT DO NOTHING` so that two
     * concurrent transactions attempting to insert the same ballot_token
     * cannot both succeed. Returns 1 if the row was inserted (this caller
     * "won" the race), 0 if a row already existed (another caller won).
     *
     * This replaces the previous saveAndFlush + catch DataIntegrityViolation
     * pattern, which could allow two concurrent inserts to both succeed
     * because Spring Data's save() uses merge() for entities with an
     * assigned ID, and merge's SELECT-then-INSERT is not atomic.
     */
    @Modifying
    @Query(value = "INSERT INTO processed_ballots (ballot_token, processed_at) " +
            "VALUES (:token, :processedAt) " +
            "ON CONFLICT (ballot_token) DO NOTHING",
            nativeQuery = true)
    int insertIfNotExists(@Param("token") UUID token,
                          @Param("processedAt") Instant processedAt);
}
package com.votingapp.tally.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Idempotency record. When a vote.cast event is processed, its ballot_token
 * is inserted here first. If the token already exists, the event is a
 * duplicate (Kafka delivered it twice) and is skipped.
 *
 * This is the D12 pattern: application-level idempotency with the ballot
 * token as the unique key.
 *
 * Note: the ballot_token is NOT a voter id. It is the opaque random UUID
 * assigned by ballot-service. Tally-service never knows which voter cast
 * a vote.
 */
@Entity
@Table(name = "processed_ballots")
public class ProcessedBallot {

    @Id
    @Column(name = "ballot_token", nullable = false, updatable = false)
    private UUID ballotToken;

    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;

    protected ProcessedBallot() {}

    public ProcessedBallot(UUID ballotToken, Instant processedAt) {
        this.ballotToken = ballotToken;
        this.processedAt = processedAt;
    }

    public UUID getBallotToken() { return ballotToken; }
    public Instant getProcessedAt() { return processedAt; }
}
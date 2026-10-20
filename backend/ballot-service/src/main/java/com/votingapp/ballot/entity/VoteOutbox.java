package com.votingapp.ballot.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Transactional outbox row. Written in the same transaction as the vote.
 * A scheduled publisher reads unsent rows, publishes them to Kafka, and
 * marks them sent. If the process crashes after DB commit but before
 * Kafka publish, the row persists and is retried.
 *
 * `attempts` counts failed publish attempts. `lastError` holds the last
 * error message. A row with attempts > max-attempts is skipped and logged
 * for manual review — do not retry forever.
 *
 * `sentAt` is NULL until the event is successfully published.
 */
@Entity
@Table(
        name = "vote_outbox",
        indexes = @Index(
                name = "idx_vote_outbox_unsent",
                columnList = "created_at")
)
public class VoteOutbox {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "event_payload", nullable = false, columnDefinition = "TEXT")
    private String eventPayload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    protected VoteOutbox() {}

    public VoteOutbox(String eventType, String eventPayload, Instant createdAt) {
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType is required");
        }
        if (eventPayload == null || eventPayload.isBlank()) {
            throw new IllegalArgumentException("eventPayload is required");
        }
        this.eventType = eventType;
        this.eventPayload = eventPayload;
        this.createdAt = createdAt;
        this.attempts = 0;
    }

    public void markSent(Instant now) {
        this.sentAt = now;
    }

    public void recordFailure(String error, Instant now) {
        this.attempts++;
        this.lastError = error;
    }

    // Getters

    public UUID getId() { return id; }
    public String getEventType() { return eventType; }
    public String getEventPayload() { return eventPayload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
}
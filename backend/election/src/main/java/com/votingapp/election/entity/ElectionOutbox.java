package com.votingapp.election.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Transactional outbox row. Same pattern as ballot-service's VoteOutbox.
 * {@code typeId} is the fully-qualified class name sent as the
 * {@code __TypeId__} header so JsonDeserializer consumers can bind the payload.
 */
@Entity
@Table(name = "election_outbox")
public class ElectionOutbox {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "topic", nullable = false, length = 100)
    private String topic;

    @Column(name = "event_key", nullable = false, length = 100)
    private String eventKey;

    @Column(name = "type_id", nullable = false, length = 200)
    private String typeId;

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

    protected ElectionOutbox() {}

    public ElectionOutbox(String topic, String eventKey, String typeId, String eventPayload, Instant createdAt) {
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("topic is required");
        }
        if (eventKey == null || eventKey.isBlank()) {
            throw new IllegalArgumentException("eventKey is required");
        }
        if (typeId == null || typeId.isBlank()) {
            throw new IllegalArgumentException("typeId is required");
        }
        if (eventPayload == null || eventPayload.isBlank()) {
            throw new IllegalArgumentException("eventPayload is required");
        }
        this.topic = topic;
        this.eventKey = eventKey;
        this.typeId = typeId;
        this.eventPayload = eventPayload;
        this.createdAt = createdAt;
        this.attempts = 0;
    }

    public void markSent(Instant now) {
        this.sentAt = now;
    }

    public void recordFailure(String error) {
        this.attempts++;
        this.lastError = error;
    }

    public UUID getId() { return id; }
    public String getTopic() { return topic; }
    public String getEventKey() { return eventKey; }
    public String getTypeId() { return typeId; }
    public String getEventPayload() { return eventPayload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
}

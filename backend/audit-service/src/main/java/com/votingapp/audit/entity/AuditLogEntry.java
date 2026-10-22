package com.votingapp.audit.entity;

import com.votingapp.audit.enums.AuditActionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * One audit log entry.
 *
 * APPEND-ONLY: the repository interface exposes only `save` and query
 * methods. No update or delete. The database-level `GRANT` in production
 * should be `INSERT` and `SELECT` only for the application user.
 *
 * Never store vote choices, ballot tokens, OTPs, passwords, or full
 * biometric data in `metadata`. Only identifiers and short reason strings.
 */
@Entity
@Table(
        name = "audit_log_entry",
        indexes = {
                @Index(name = "idx_audit_actor", columnList = "actor_id"),
                @Index(name = "idx_audit_action", columnList = "action_type"),
                @Index(name = "idx_audit_target", columnList = "target_id"),
                @Index(name = "idx_audit_occurred", columnList = "occurred_at")
        }
)
public class AuditLogEntry {

    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    @Column(name = "actor_role", length = 32, updatable = false)
    private String actorRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 64, updatable = false)
    private AuditActionType actionType;

    @Column(name = "target_id", updatable = false)
    private UUID targetId;

    @Column(name = "reason", length = 500, updatable = false)
    private String reason;

    @Column(name = "metadata", columnDefinition = "TEXT", updatable = false)
    private String metadata;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected AuditLogEntry() {}

    public AuditLogEntry(UUID eventId,
                         UUID actorId,
                         String actorRole,
                         AuditActionType actionType,
                         UUID targetId,
                         String reason,
                         String metadata,
                         Instant occurredAt) {
        this.eventId = eventId;
        this.actorId = actorId;
        this.actorRole = actorRole;
        this.actionType = actionType;
        this.targetId = targetId;
        this.reason = reason;
        this.metadata = metadata;
        this.occurredAt = occurredAt;
    }

    // Getters (no setters — append-only)

    public UUID getEventId() { return eventId; }
    public UUID getActorId() { return actorId; }
    public String getActorRole() { return actorRole; }
    public AuditActionType getActionType() { return actionType; }
    public UUID getTargetId() { return targetId; }
    public String getReason() { return reason; }
    public String getMetadata() { return metadata; }
    public Instant getOccurredAt() { return occurredAt; }
}
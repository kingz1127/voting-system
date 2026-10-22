package com.votingapp.common.events;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Payload of the `audit.log` topic.
 *
 * This is the ONLY topic audit-service consumes. It MUST NOT subscribe to
 * vote.cast or tally.updated. A test (TopicSubscriptionTest) enforces this.
 *
 * SECURITY: `metadata` MUST NOT contain vote selections, ballot tokens,
 * individual vote data, plaintext credentials, OTPs, or full biometric
 * data. It is meant to carry identifiers (targetId, adminId) and small
 * reason strings. A test in the audit-service verifies that no field in
 * the metadata map is called "choice", "candidate", "ballotToken", "otp",
 * or "password".
 */
public record AuditLogEvent(
        UUID eventId,
        UUID actorId,
        String actorRole,
        String actionType,
        UUID targetId,
        String reason,
        Map<String, String> metadata,
        Instant occurredAt
) {
    public AuditLogEvent {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(actionType, "actionType");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
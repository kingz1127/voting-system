package com.votingapp.common.events;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Payload of the `notification.requested` topic.
 *
 * This is the ONLY topic notification-service consumes. It MUST NOT
 * subscribe to vote.cast or tally.updated. A test (TopicSubscriptionTest)
 * enforces this.
 *
 * The `templateData` map carries the data needed to render the notification
 * (e.g., OTP code, recipient name, action link). It is held in memory by
 * notification-service and passed to the provider. It is NEVER persisted.
 *
 * schema history:
 *   v1 — initial definition.
 */
public record NotificationRequestedEvent(
        UUID requestId,
        String recipient,
        String type,
        String channel,
        Map<String, String> templateData,
        Instant requestedAt
) {
    public NotificationRequestedEvent {
        Objects.requireNonNull(requestId, "requestId");
        Objects.requireNonNull(recipient, "recipient");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(templateData, "templateData");
        Objects.requireNonNull(requestedAt, "requestedAt");
    }
}
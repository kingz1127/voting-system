package com.votingapp.common.events;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Envelope wrapping every Kafka event in the system.
 *
 * Carries metadata only. The domain payload is the type parameter T.
 *
 * Fields:
 *   eventId       - unique per event; used for consumer-side idempotency.
 *   eventType     - logical name, e.g. "VoteCast".
 *   schemaVersion - increment on any breaking change to T.
 *   occurredAt    - when the producing service decided the event happened.
 *   correlationId - propagated from the inbound HTTP request if available.
 *   payload       - the typed body.
 *
 * Do not put voterId, deviceId, or any ballot-identifying data into the
 * envelope. If an event needs a subject identifier, keep it inside the
 * payload so it can be audited and validated per event type.
 */
public record EventEnvelope<T>(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        String correlationId,
        T payload
) {

    public EventEnvelope {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(payload, "payload");
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be >= 1");
        }
        if (eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
    }

    public static <T> EventEnvelope<T> of(String eventType,
                                          int schemaVersion,
                                          String correlationId,
                                          T payload) {
        return new EventEnvelope<>(
                UUID.randomUUID(),
                eventType,
                schemaVersion,
                Instant.now(),
                correlationId,
                payload
        );
    }
}
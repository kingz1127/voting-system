package com.votingapp.common.events;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Published by election-service (via its transactional outbox) on topic
 * {@code election.status-changed} when an election cycle closes.
 *
 * <ul>
 *   <li>{@code status}: "CLOSED" (the only transition consumers act on).</li>
 *   <li>{@code closureKind}: "SCHEDULED" (timed out by itself) or "FORCED"
 *       (closed early by a Super Admin).</li>
 * </ul>
 *
 * Consumers:
 * <ul>
 *   <li>FORCED: ballot-service, tally-service and live-results-service WIPE
 *       every vote, count and snapshot for the cycle.</li>
 *   <li>SCHEDULED: tally-service re-publishes the final counts as publicly
 *       visible; live-results-service keeps them for the retention window.</li>
 * </ul>
 *
 * Plain strings (not enums) so common stays free of election-service types.
 */
public record ElectionStatusChangedEvent(
        UUID electionCycleId,
        String status,
        String closureKind,
        Instant closedAt,
        UUID actorId,
        String reason,
        Instant occurredAt
) {
    public static final String STATUS_CLOSED = "CLOSED";
    public static final String KIND_SCHEDULED = "SCHEDULED";
    public static final String KIND_FORCED = "FORCED";

    public ElectionStatusChangedEvent {
        Objects.requireNonNull(electionCycleId, "electionCycleId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}

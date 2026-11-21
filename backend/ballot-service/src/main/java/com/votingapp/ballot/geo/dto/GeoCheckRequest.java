package com.votingapp.ballot.geo.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

/**
 * What the phone reports. Coordinates are used for this one decision only and
 * are never stored. The server does not trust {@code mockLocation} / {@code vpnActive}
 * as proof of innocence: they can only make a check STRICTER, never looser.
 */
public record GeoCheckRequest(
        @NotNull UUID electionCycleId,
        Double latitude,
        Double longitude,
        Double accuracyMeters,
        Instant capturedAt,
        Boolean mockLocation,
        Boolean vpnActive
) {
}

package com.votingapp.ballot.geo.dto;

import java.time.Instant;

/** allowed=false carries a machine {@code code} (see GeoDecisionEngine.Code) and whether a retry can help. */
public record GeoCheckResponse(
        boolean allowed,
        String code,
        boolean retryable,
        String level,
        String message,
        String geoPass,
        Instant expiresAt
) {
}

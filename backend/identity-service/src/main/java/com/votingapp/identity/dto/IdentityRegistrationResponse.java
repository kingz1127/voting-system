package com.votingapp.identity.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Response of POST /identity/register.
 *
 * Deliberately does not echo back dateOfBirth, stateOfOrigin, lgaOfOrigin,
 * or stateOfResidence. The caller already knows them, and not returning them
 * limits accidental leakage into logs and analytics.
 */
public record IdentityRegistrationResponse(
        UUID id,
        String appIdentityNumber,
        String status,
        Instant issuedAt
) {
}
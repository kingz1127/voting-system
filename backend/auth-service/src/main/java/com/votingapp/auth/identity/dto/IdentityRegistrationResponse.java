package com.votingapp.auth.identity.dto;

import java.time.Instant;
import java.util.UUID;

public record IdentityRegistrationResponse(
        UUID id,
        String appIdentityNumber,
        String status,
        Instant issuedAt,
        /** Id of the voter's login account; the voter profile must be created with this userId. */
        UUID userId
) {}
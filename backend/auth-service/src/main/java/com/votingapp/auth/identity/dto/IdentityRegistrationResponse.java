package com.votingapp.auth.identity.dto;

import java.time.Instant;
import java.util.UUID;

public record IdentityRegistrationResponse(
        UUID id,
        String appIdentityNumber,
        String status,
        Instant issuedAt
) {}
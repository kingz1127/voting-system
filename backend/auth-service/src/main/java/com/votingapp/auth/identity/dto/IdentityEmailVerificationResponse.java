package com.votingapp.auth.identity.dto;

import java.time.Instant;
import java.util.UUID;

public record IdentityEmailVerificationResponse(
        UUID identityId,
        String appIdentityNumber,
        String status,
        Instant emailVerifiedAt
) {}
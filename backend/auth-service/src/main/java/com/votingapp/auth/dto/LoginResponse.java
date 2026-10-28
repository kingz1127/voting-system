package com.votingapp.auth.dto;

import com.votingapp.common.enums.UserRole;

import java.time.Instant;
import java.util.UUID;

public record LoginResponse(
        String accessToken,
        Instant accessTokenExpiresAt,
        String refreshToken,
        UUID sessionId,
        UserRole role,
        boolean requiresPasswordChange
) {}
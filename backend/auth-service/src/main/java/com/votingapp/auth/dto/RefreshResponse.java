package com.votingapp.auth.dto;

import java.time.Instant;

public record RefreshResponse(
        String accessToken,
        Instant accessTokenExpiresAt,
        String refreshToken
) {}
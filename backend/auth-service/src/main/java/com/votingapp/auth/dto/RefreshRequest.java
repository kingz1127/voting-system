package com.votingapp.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RefreshRequest(
        @NotNull
        UUID sessionId,

        @NotBlank @Size(max = 200)
        String refreshToken,

        @NotBlank @Size(max = 200)
        String deviceId
) {}
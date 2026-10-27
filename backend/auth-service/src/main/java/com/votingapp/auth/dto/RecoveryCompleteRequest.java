package com.votingapp.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RecoveryCompleteRequest(
        @NotNull
        UUID recoveryId,

        @NotBlank
        @Size(min = 12, max = 128,
                message = "Password must be between 12 and 128 characters")
        String newPassword
) {}
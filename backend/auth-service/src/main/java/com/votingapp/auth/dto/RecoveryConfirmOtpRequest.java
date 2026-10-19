package com.votingapp.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RecoveryConfirmOtpRequest(
        @NotNull UUID recoveryId,
        @NotBlank @Size(min = 4, max = 12) String otp
) {}
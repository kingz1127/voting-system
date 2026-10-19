package com.votingapp.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RecoveryConfirmBiometricRequest(
        @NotNull UUID recoveryId,
        @NotBlank @Size(max = 200) String newDeviceId
) {}
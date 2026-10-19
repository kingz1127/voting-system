package com.votingapp.auth.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record RecoveryCompleteRequest(
        @NotNull UUID recoveryId
) {}
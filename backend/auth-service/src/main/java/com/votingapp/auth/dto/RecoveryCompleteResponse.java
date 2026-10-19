package com.votingapp.auth.dto;

import java.util.UUID;

public record RecoveryCompleteResponse(
        UUID userId,
        String email,
        String newDeviceId,
        String message
) {}
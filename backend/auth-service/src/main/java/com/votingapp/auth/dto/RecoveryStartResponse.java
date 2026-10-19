package com.votingapp.auth.dto;

import java.util.UUID;

public record RecoveryStartResponse(
        UUID recoveryId,
        String stage,
        String note
) {}
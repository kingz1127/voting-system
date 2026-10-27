package com.votingapp.auth.dto;

import com.votingapp.auth.enums.OtpPurpose;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record OtpResendRequest(
        @NotNull UUID userId,
        @NotNull OtpPurpose purpose
) {}
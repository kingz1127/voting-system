package com.votingapp.auth.dto;

import com.votingapp.auth.enums.OtpPurpose;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record OtpVerifyRequest(
        @NotNull UUID userId,
        @NotNull OtpPurpose purpose,
        @NotBlank @Size(min = 4, max = 12) String code
) {}
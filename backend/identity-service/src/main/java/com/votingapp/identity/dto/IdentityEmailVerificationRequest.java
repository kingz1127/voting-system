package com.votingapp.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record IdentityEmailVerificationRequest(
        @NotBlank @Size(max = 32)
        String appIdentityNumber,

        @NotBlank
        @Pattern(regexp = "\\d{6}", message = "OTP must be exactly 6 digits")
        String otp
) {}
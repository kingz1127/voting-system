package com.votingapp.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record IdentityVerificationRequest(
        @NotBlank @Size(max = 32)
        String appIdentityNumber,

        @NotBlank @Size(max = 200)
        String fullName,

        @NotBlank @Size(max = 500)
        String selfieRef
) {}
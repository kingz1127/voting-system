package com.votingapp.voter.dto;

import com.votingapp.common.enums.NigerianState;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record VoterRegistrationRequest(
        UUID userId,
        @NotBlank String appIdentityNumber,
        @NotBlank String fullName,
        @NotNull NigerianState registeredState,
        @NotBlank String registeredLga,
        @NotBlank String registeredWard,
        String selfieRef,   // ignored: the photo now arrives as the "selfie" file part
        @Email String email,
        String dateOfBirth
) {}
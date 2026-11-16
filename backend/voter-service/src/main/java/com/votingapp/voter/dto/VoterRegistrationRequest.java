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
        @NotBlank String selfieRef,
        @Email String email,
        String dateOfBirth
) {}
package com.votingapp.auth.identity.dto;

import com.votingapp.common.enums.NigerianState;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record IdentityRegistrationRequest(
        @NotBlank @Size(max = 200) String fullName,
        @NotNull @Past LocalDate dateOfBirth,
        @NotNull NigerianState stateOfOrigin,
        @NotBlank @Size(max = 100) String lgaOfOrigin,
        @NotNull NigerianState stateOfResidence,
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(max = 500) String selfieRef,
        String password // <-- Add this
) {}
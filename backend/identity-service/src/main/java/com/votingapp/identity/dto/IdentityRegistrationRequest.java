package com.votingapp.identity.dto;

import com.votingapp.common.enums.NigerianState;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Payload of POST /identity/register.
 *
 * dateOfBirth is a full LocalDate, not a year, so that age can be computed
 * exactly. The selfie binary is not part of this DTO — selfieRef is an
 * opaque reference into an object store whose contract is defined separately.
 */
public record IdentityRegistrationRequest(

        @NotBlank
        @Size(max = 200)
        String fullName,

        @NotNull
        @Past
        LocalDate dateOfBirth,

        @NotNull
        NigerianState stateOfOrigin,

        @NotBlank
        @Size(max = 100)
        String lgaOfOrigin,

        @NotNull
        NigerianState stateOfResidence,

        @NotBlank
        @Email
        @Size(max = 320)
        String email,

        @NotBlank
        @Size(max = 500)
        String selfieRef
) {
}
package com.votingapp.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Re-enter your password to authorise ONE dangerous action on ONE resource. */
public record StepUpRequest(
        @NotBlank @Size(max = 128) String password,
        @NotBlank @Size(max = 64) String action,
        @NotNull UUID resourceId
) {
}

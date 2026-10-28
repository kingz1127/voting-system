package com.votingapp.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for POST /auth/change-password.
 *
 * Used by:
 *   1. Admins who received a temporary password by email (firstLogin = true)
 *      — they must change it before using other endpoints.
 *   2. Any authenticated user changing their password voluntarily.
 *
 * The currentPassword field is always required. Even for the first-login
 * case, the caller must know the temporary password they were given.
 *
 * newPassword must meet minimum strength: 12 chars. Additional rules
 * (uppercase, symbol, etc.) are enforced at the service layer if added later.
 */
public record ChangePasswordRequest(
        @NotBlank
        @Size(max = 200)
        String currentPassword,

        @NotBlank
        @Size(min = 12, max = 128,
                message = "Password must be between 12 and 128 characters")
        String newPassword
) {}
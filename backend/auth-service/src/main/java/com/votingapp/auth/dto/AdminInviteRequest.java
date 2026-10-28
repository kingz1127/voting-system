package com.votingapp.auth.dto;

import com.votingapp.auth.enums.AdminScopeType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request body for POST /admin/users/invite.
 *
 * Creates an ADMIN account with the given email as loginId, generates a
 * temporary password, publishes an ADMIN_INVITATION notification, and
 * creates an AdminAssignment for the given scope. The invited admin has
 * 72 hours to log in and change their password before the temp expires.
 */
public record AdminInviteRequest(
        @NotBlank
        @Email
        @Size(max = 320)
        String email,

        @NotNull
        AdminScopeType scopeType,

        @NotBlank
        @Size(max = 200)
        String scopeValue,

        @Size(max = 500)
        String notes
) {}
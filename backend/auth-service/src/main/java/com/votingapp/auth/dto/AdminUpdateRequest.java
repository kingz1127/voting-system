package com.votingapp.auth.dto;

import com.votingapp.auth.enums.AdminScopeType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Request body for PATCH /admin/users/{userId}.
 *
 * Every field is optional; only the ones present are applied. At least one
 * field must be non-null, or the request is rejected with 400.
 *
 * <pre>
 *   email              — change the admin's email (and loginId). Notifies
 *                        the new address and requires email re-verification.
 *   addScopeType +     — assign an additional scope to the admin
 *   addScopeValue
 *   revokeAssignmentId — revoke an existing assignment by its ID
 * </pre>
 */
public record AdminUpdateRequest(
        @Email
        @Size(max = 320)
        String email,

        AdminScopeType addScopeType,

        @Size(max = 200)
        String addScopeValue,

        UUID revokeAssignmentId,

        @Size(max = 500)
        String notes
) {}
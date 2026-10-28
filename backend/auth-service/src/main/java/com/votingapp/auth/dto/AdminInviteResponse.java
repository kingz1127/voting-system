package com.votingapp.auth.dto;

import com.votingapp.auth.enums.AdminScopeType;

import java.time.Instant;
import java.util.UUID;

/**
 * Response body for POST /admin/users/invite.
 *
 * Deliberately does NOT include the temporary password. The password is
 * delivered only by email (which is the point of the invitation flow).
 * Anyone with API access to this response cannot use the account.
 */
public record AdminInviteResponse(
        UUID userId,
        String email,
        AdminScopeType scopeType,
        String scopeValue,
        Instant createdAt,
        Instant tempPasswordExpiresAt,
        String message
) {}
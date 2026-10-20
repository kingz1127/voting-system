package com.votingapp.candidate.security;

import com.votingapp.common.enums.UserRole;

import java.util.UUID;

/**
 * Authenticated caller identity, populated by GatewayHeaderAuthFilter from
 * X-User-Id and X-User-Role headers.
 *
 * See the election-service copy of this class for the same security model.
 * In production, the API Gateway sets these headers. Before Batch 9, this
 * service must not be directly reachable from the public internet.
 */
public record AuthenticationPrincipal(
        UUID userId,
        UserRole role
) {
}
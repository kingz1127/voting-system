package com.votingapp.election.security;

import com.votingapp.common.enums.UserRole;

import java.util.UUID;

/**
 * The authenticated caller's identity, populated by GatewayHeaderAuthFilter
 * from X-User-Id and X-User-Role headers.
 *
 * In production, these headers are set by the API Gateway, which validates
 * the JWT first. In development (no gateway yet), they are set by tests or
 * by any client, which is why election-service must not be exposed to the
 * public internet until Batch 9 deploys the gateway with header-stripping.
 */
public record AuthenticationPrincipal(
        UUID userId,
        UserRole role
) {
}
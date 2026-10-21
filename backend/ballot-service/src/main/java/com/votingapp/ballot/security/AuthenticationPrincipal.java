package com.votingapp.ballot.security;

import com.votingapp.common.enums.UserRole;

import java.util.UUID;

/**
 * Authenticated caller identity. Populated by GatewayHeaderAuthFilter from
 * X-User-Id and X-User-Role headers.
 *
 * Same pattern as election-service, candidate-service, and voter-service.
 * In production, the API Gateway sets these headers. Before Batch 9, this
 * service must not be directly reachable from the public internet.
 */
public record AuthenticationPrincipal(
        UUID userId,
        UserRole role
) {
}
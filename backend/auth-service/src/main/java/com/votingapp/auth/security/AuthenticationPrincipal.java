package com.votingapp.auth.security;

import com.votingapp.common.enums.UserRole;

import java.util.UUID;

/**
 * The authenticated caller's identity, placed in the SecurityContext by
 * JwtAuthenticationFilter. Controllers access it through the standard
 * Spring Security mechanism or through RequestContext helper.
 */
public record AuthenticationPrincipal(
        UUID userId,
        UserRole role,
        UUID sessionId
) {
}
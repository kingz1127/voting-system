package com.votingapp.auth.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Convenience helper to get the current authenticated principal. Controllers
 * call this instead of repeatedly fetching from SecurityContextHolder.
 *
 * Returns null if called outside an authenticated request. Controllers on
 * secured endpoints can assume non-null because SecurityConfig enforces auth.
 */
public final class RequestContext {

    private RequestContext() {}

    public static AuthenticationPrincipal currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthenticationPrincipal p)) {
            return null;
        }
        return p;
    }

    public static AuthenticationPrincipal requirePrincipal() {
        AuthenticationPrincipal p = currentPrincipal();
        if (p == null) {
            throw new IllegalStateException(
                    "requirePrincipal called on an unauthenticated request — "
                            + "check SecurityConfig: endpoint should not be permitAll");
        }
        return p;
    }
}
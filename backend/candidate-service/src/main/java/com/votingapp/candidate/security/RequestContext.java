package com.votingapp.candidate.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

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
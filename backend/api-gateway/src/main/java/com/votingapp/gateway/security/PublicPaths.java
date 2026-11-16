package com.votingapp.gateway.security;

import java.util.List;

/**
 * Path configuration for the gateway's auth filter.
 *
 * PUBLIC: requests that do not require a JWT. These are matched before any
 * JWT validation happens. They are forwarded to the downstream service as
 * they are.
 *
 * BLOCKED: requests that must never reach the downstream service from the
 * public internet. These return 404. The endpoint exists in the service but
 * is only callable from another service on the internal network.
 *
 * Everything else requires a valid JWT. The JWT filter rejects the request
 * with 401 if the JWT is missing, invalid, or expired.
 */
public final class PublicPaths {

    private PublicPaths() {}

    /** Paths that do not require authentication. */
    public static final List<String> PUBLIC = List.of(
            "/actuator/health",
            "/actuator/health/**",
            "/actuator/info",
            "/identity/register",
            "/identity/verify-email",
            "/auth/otp/resend",
            "/auth/login",
            "/auth/refresh",
            "/auth/otp/verify",
            "/auth/recovery/start",
            "/auth/recovery/confirm-otp",
            "/auth/recovery/confirm-biometric",
            "/auth/recovery/complete",
            "/geo/lgas",
            "/live-results",
            "/ws",
            "/swagger-ui.html",
            "/v3/api-docs",
            "/v3/api-docs/swagger-config"
            // Note: /live-results/**, /swagger-ui/**, /webjars/**,
            // and per-service /v3/api-docs are added as prefix matches below.
    );

    /** Prefixes that do not require authentication. */
    public static final List<String> PUBLIC_PREFIXES = List.of(
            "/live-results/",
            "/ws/",
            "/swagger-ui/",
            "/webjars/",
            "/uploads/candidate-photos/",
            "/voters/register"
            // The per-service proxied docs (/identity-service/v3/api-docs,
            // /audit-service/v3/api-docs, etc.) are matched by suffix in
            // isPublic() below.
    );

    /**
     * Paths that must return 404 through the gateway.
     * These endpoints are only callable from the internal network.
     */
    public static final List<String> BLOCKED = List.of(
            "/identity/verify"
    );

    public static boolean isPublic(String path) {
        if (PUBLIC.contains(path)) {
            return true;
        }
        for (String prefix : PUBLIC_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        // Proxied service docs — /identity-service/v3/api-docs,
        // /audit-service/v3/api-docs, etc. Matched by suffix so we
        // don't have to enumerate every service.
        if (path.endsWith("/v3/api-docs")) {
            return true;
        }
        // POST /identity/{id}/resend-verification (public, anti-enumeration
        // response). The id segment varies, so match by shape.
        if (path.startsWith("/identity/") && path.endsWith("/resend-verification")) {
            return true;
        }
        return false;
    }

    public static boolean isBlocked(String path) {
        return BLOCKED.contains(path);
    }
}
package com.votingapp.auth.util;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Extracts the client IP from a request, honoring reverse-proxy headers.
 *
 * <p>Order of precedence:
 * <ol>
 *   <li>{@code X-Forwarded-For} first entry (the original client).</li>
 *   <li>{@code X-Real-IP} (some proxies set only this).</li>
 *   <li>{@link HttpServletRequest#getRemoteAddr()} (direct connection).</li>
 * </ol>
 *
 * <p>SECURITY NOTE: X-Forwarded-For is attacker-controllable if the
 * request bypasses the trusted proxy. In the current deployment, the
 * gateway is the only public entry point and forwards
 * X-Forwarded-For. Direct calls to auth-service (port 8083) are only
 * possible from inside the Docker network — which is trusted. In any
 * deployment where auth-service is directly exposed, this must be
 * revisited: only trust X-Forwarded-For if the request's remote address
 * is a known proxy address.
 *
 * <p>This method never returns null. Falls back to the empty string
 * (which is then hashed to a stable bucket key — attacks from such
 * requests share one bucket, which is the conservative choice).
 */
public final class ClientIpExtractor {

    private ClientIpExtractor() {}

    public static String extract(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            String first = (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String remote = request.getRemoteAddr();
        return remote == null ? "" : remote;
    }
}
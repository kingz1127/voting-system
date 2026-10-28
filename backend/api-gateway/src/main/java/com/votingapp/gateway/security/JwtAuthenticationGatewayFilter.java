package com.votingapp.gateway.security;

import com.votingapp.common.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Validates the JWT on every request that is not on the public allow list.
 *
 * Flow:
 *   1. If the path is blocked (/identity/verify) → 404.
 *   2. If the path is public → forward without any JWT check.
 *   3. Otherwise:
 *      a. Read Authorization: Bearer <token>
 *      b. Validate signature, expiry, issuer.
 *      c. If invalid → 401.
 *      d. If valid → extract sub (userId), role, firstLogin claims.
 *      e. If firstLogin == "true":
 *           - Allow only /auth/change-password and /auth/logout.
 *           - All other paths → 403 {"error":"PASSWORD_CHANGE_REQUIRED"}.
 *      f. Inject X-User-Id, X-User-Role, X-User-First-Login headers.
 *      g. Forward.
 *
 * Runs at order 10 — after HeaderStrippingFilter (which strips client-supplied
 * X-User-* headers) but before route forwarding.
 */
@Component
public class JwtAuthenticationGatewayFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationGatewayFilter.class);
    private static final String BEARER = "Bearer ";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_FIRST_LOGIN = "firstLogin";

    /**
     * Paths that remain accessible while firstLogin = true.
     * The admin can only change their password or log out.
     */
    private static final String[] FIRST_LOGIN_ALLOWED_PATHS = {
            "/auth/change-password",
            "/auth/logout"
    };

    private final SecretKey signingKey;
    private final String issuer;
    private final ErrorResponseWriter errorWriter;

    public JwtAuthenticationGatewayFilter(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.issuer:votingapp-auth}") String issuer,
            ErrorResponseWriter errorWriter) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "app.jwt.secret (JWT_SIGNING_KEY) is required at the gateway. " +
                            "It must match auth-service's signing key.");
        }
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "app.jwt.secret must be at least 32 bytes (got " + bytes.length + ")");
        }
        this.signingKey = Keys.hmacShaKeyFor(bytes);
        this.issuer = issuer;
        this.errorWriter = errorWriter;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();

        // 1. Blocked paths → 404
        if (PublicPaths.isBlocked(path)) {
            return errorWriter.write(exchange, HttpStatus.NOT_FOUND,
                    "Not found", "This endpoint is not accessible through the gateway");
        }

        // 2. Public paths → forward without JWT check
        if (PublicPaths.isPublic(path)) {
            return chain.filter(exchange);
        }

        // 3. JWT validation
        String authHeader = exchange.getRequest().getHeaders().getFirst("Authorization");
        if (authHeader == null || !authHeader.startsWith(BEARER)) {
            return errorWriter.write(exchange, HttpStatus.UNAUTHORIZED,
                    "Unauthorized", "Authentication required");
        }

        String token = authHeader.substring(BEARER.length()).trim();
        if (token.isEmpty()) {
            return errorWriter.write(exchange, HttpStatus.UNAUTHORIZED,
                    "Unauthorized", "Authentication required");
        }

        try {
            Jws<Claims> parsed = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(issuer)
                    .build()
                    .parseSignedClaims(token);

            Claims claims = parsed.getPayload();
            String userId = claims.getSubject();
            String roleClaim = claims.get(CLAIM_ROLE, String.class);
            String firstLoginClaim = claims.get(CLAIM_FIRST_LOGIN, String.class);

            if (userId == null || roleClaim == null) {
                return errorWriter.write(exchange, HttpStatus.UNAUTHORIZED,
                        "Unauthorized", "Token missing required claims");
            }

            // Validate role is a known UserRole
            try {
                UserRole.valueOf(roleClaim);
            } catch (IllegalArgumentException e) {
                return errorWriter.write(exchange, HttpStatus.UNAUTHORIZED,
                        "Unauthorized", "Token has invalid role claim");
            }

            // Check expiry explicitly (belt and braces)
            Date exp = claims.getExpiration();
            if (exp == null || exp.toInstant().isBefore(java.time.Instant.now())) {
                return errorWriter.write(exchange, HttpStatus.UNAUTHORIZED,
                        "Unauthorized", "Token expired");
            }

            // ─── FIRST-LOGIN ENFORCEMENT ────────────────────────────
            // Tokens issued before this feature have no firstLogin claim;
            // treat them as firstLogin = false (backwards compatible).
            boolean firstLogin = "true".equalsIgnoreCase(firstLoginClaim);

            if (firstLogin && !isAllowedDuringFirstLogin(path)) {
                log.info("Blocked request to {} because token has firstLogin=true", path);
                return errorWriter.write(exchange, HttpStatus.FORBIDDEN,
                        "Password change required",
                        "You must change your password before using the application. "
                                + "POST /auth/change-password.");
            }
            // ────────────────────────────────────────────────────────

            // Inject fresh headers (including firstLogin for downstream services)
            ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                    .header("X-User-Id", userId)
                    .header("X-User-Role", roleClaim)
                    .header("X-User-First-Login", Boolean.toString(firstLogin))
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());

        } catch (JwtException e) {
            log.debug("JWT validation failed: {}", e.getMessage());
            return errorWriter.write(exchange, HttpStatus.UNAUTHORIZED,
                    "Unauthorized", "Authentication failed");
        } catch (RuntimeException e) {
            log.error("Unexpected error in JWT filter: {}", e.getMessage(), e);
            return errorWriter.write(exchange, HttpStatus.INTERNAL_SERVER_ERROR,
                    "Internal error", "An unexpected error occurred");
        }
    }

    private static boolean isAllowedDuringFirstLogin(String path) {
        for (String allowed : FIRST_LOGIN_ALLOWED_PATHS) {
            if (path.equals(allowed) || path.startsWith(allowed + "/")) {
                return true;
            }
        }
        // Also allow actuator for health probes
        if (path.startsWith("/actuator/")) {
            return true;
        }
        return false;
    }

    @Override
    public int getOrder() {
        return 10;
    }
}
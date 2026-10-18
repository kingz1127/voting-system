package com.votingapp.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * JWT configuration. Bound from `app.jwt.*` in application.yml.
 *
 * The secret is optional in dev. If absent, JwtService generates an ephemeral
 * random secret on startup. If present, it must be at least 32 bytes of
 * high-entropy data.
 *
 * Never commit a real secret. Use environment variables locally
 * (JWT_SIGNING_KEY) and Kubernetes Secrets / a secrets manager in production.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String secret,
        String issuer,
        Duration accessTokenTtl,
        Duration refreshTokenTtl
) {
    public JwtProperties {
        if (issuer == null || issuer.isBlank()) {
            issuer = "votingapp-auth";
        }
        if (accessTokenTtl == null) {
            accessTokenTtl = Duration.ofMinutes(15);
        }
        if (refreshTokenTtl == null) {
            refreshTokenTtl = Duration.ofDays(7);
        }
        if (accessTokenTtl.isNegative() || accessTokenTtl.isZero()) {
            throw new IllegalArgumentException("app.jwt.access-token-ttl must be positive");
        }
        if (refreshTokenTtl.isNegative() || refreshTokenTtl.isZero()) {
            throw new IllegalArgumentException("app.jwt.refresh-token-ttl must be positive");
        }
    }
}
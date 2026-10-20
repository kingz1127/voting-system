package com.votingapp.candidate.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration for the auth-service HTTP client.
 * Bound from `app.services.auth.*` in application.yml.
 *
 * The timeout applies to the total round-trip of a single call.
 * Set conservatively — a slow auth-service should fail the candidate
 * registration request rather than hang for 30 seconds.
 */
@ConfigurationProperties(prefix = "app.services.auth")
public record AuthServiceProperties(
        String baseUrl,
        Duration timeout
) {
    public AuthServiceProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("app.services.auth.base-url is required");
        }
        if (timeout == null) {
            timeout = Duration.ofSeconds(5);
        }
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("app.services.auth.timeout must be positive");
        }
    }
}
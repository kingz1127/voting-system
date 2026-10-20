package com.votingapp.voter.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration for identity-service HTTP client.
 * Bound from `app.services.identity.*` in application.yml.
 *
 * The service-token must match the value configured on identity-service's
 * `app.internal.service-token`. It is a shared secret used for lightweight
 * service-to-service authentication until mTLS arrives in Batch 9.
 */
@ConfigurationProperties(prefix = "app.services.identity")
public record IdentityServiceProperties(
        String baseUrl,
        Duration timeout,
        String serviceToken
) {
    public IdentityServiceProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("app.services.identity.base-url is required");
        }
        if (timeout == null) {
            timeout = Duration.ofSeconds(5);
        }
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("app.services.identity.timeout must be positive");
        }
        // serviceToken can be empty at startup; the client will fail closed
        // when calling. Configure via IDENTITY_SERVICE_TOKEN env var.
    }
}
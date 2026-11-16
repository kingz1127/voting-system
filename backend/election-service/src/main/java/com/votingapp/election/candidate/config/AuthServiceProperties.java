package com.votingapp.election.candidate.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.services.auth")
public record AuthServiceProperties(
        String baseUrl,
        Duration timeout,
        String serviceToken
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
        if (serviceToken != null && serviceToken.isBlank()) {
            serviceToken = null;
        }
    }

    public boolean hasServiceToken() {
        return serviceToken != null && !serviceToken.isBlank();
    }
}
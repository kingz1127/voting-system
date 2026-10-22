package com.votingapp.tally.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.services.election")
public record ElectionServiceProperties(String baseUrl, Duration timeout) {
    public ElectionServiceProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("app.services.election.base-url is required");
        }
        if (timeout == null) {
            timeout = Duration.ofSeconds(5);
        }
    }
}
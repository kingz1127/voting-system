package com.votingapp.ballot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.services.voter")
public record VoterServiceProperties(String baseUrl, Duration timeout) {
    public VoterServiceProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("app.services.voter.base-url is required");
        }
        if (timeout == null) timeout = Duration.ofSeconds(5);
    }
}
package com.votingapp.election.candidate.client.impl;

import com.votingapp.election.candidate.client.AuthServiceClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Component
public class AuthServiceClientImpl implements AuthServiceClient {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceClientImpl.class);
    private final WebClient webClient;
    private final String serviceToken;

    public AuthServiceClientImpl(
            WebClient.Builder builder,
            @Value("${app.services.auth.base-url:http://localhost:8083}") String baseUrl,
            @Value("${app.services.auth.service-token:votingapp-internal-secret-token}") String serviceToken) {
        this.webClient = builder.baseUrl(baseUrl).build();
        this.serviceToken = serviceToken;
    }

    @Override
    public boolean hasOfficeScope(UUID adminId, UUID officeId) {
        if (adminId == null || officeId == null) return false;
        if (serviceToken == null || serviceToken.isBlank()) {
            log.warn("Auth service-token not configured; rejecting scope check");
            return false;
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/internal/has-scope")
                            .queryParam("adminId", adminId.toString())
                            .queryParam("scopeType", "OFFICE")
                            .queryParam("scopeValue", officeId.toString())
                            .build())
                    .header("X-Service-Token", serviceToken)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                            .map(b -> new RuntimeException("auth error: " + b)))
                    .bodyToMono(Map.class)
                    .block(Duration.ofSeconds(5));

            return body != null && Boolean.TRUE.equals(body.get("hasScope"));
        } catch (Exception e) {
            log.warn("Failed checking scope for admin {} on office {}: {}", adminId, officeId, e.getMessage());
            return false;
        }
    }
}
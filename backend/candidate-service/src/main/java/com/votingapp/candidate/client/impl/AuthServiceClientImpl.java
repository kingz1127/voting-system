package com.votingapp.candidate.client.impl;

import com.votingapp.candidate.client.AuthServiceClient;
import com.votingapp.candidate.config.AuthServiceProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private final AuthServiceProperties properties;

    public AuthServiceClientImpl(WebClient.Builder builder, AuthServiceProperties properties) {
        this.webClient = builder
                .baseUrl(properties.baseUrl())
                .build();
        this.properties = properties;
    }

    @Override
    public boolean hasOfficeScope(UUID adminId, UUID officeId) {
        if (adminId == null || officeId == null) {
            return false;
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/admin/assignments/{adminId}/has-scope")
                            .queryParam("scopeType", "OFFICE")
                            .queryParam("scopeValue", officeId.toString())
                            .build(adminId))
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, response ->
                            response.bodyToMono(String.class)
                                    .map(b -> new RuntimeException(
                                            "auth-service has-scope returned "
                                                    + response.statusCode() + ": " + b)))
                    .bodyToMono(Map.class)
                    .block(properties.timeout());

            if (body == null) {
                log.warn("auth-service has-scope returned empty body for admin={} office={}",
                        adminId, officeId);
                return false;
            }
            Object scopeValue = body.get("hasScope");
            return Boolean.TRUE.equals(scopeValue);
        } catch (RuntimeException e) {
            log.warn("auth-service has-scope check failed for admin={} office={}: {}",
                    adminId, officeId, e.getMessage());
            return false;  // fail-closed
        }
    }
}
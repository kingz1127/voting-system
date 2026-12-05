package com.votingapp.voter.client.impl;

import com.votingapp.voter.client.IdentityServiceClient;
import com.votingapp.voter.config.IdentityServiceProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
public class IdentityServiceClientImpl implements IdentityServiceClient {

    private static final Logger log = LoggerFactory.getLogger(IdentityServiceClientImpl.class);

    private final WebClient webClient;
    private final IdentityServiceProperties properties;

    public IdentityServiceClientImpl(WebClient.Builder builder, IdentityServiceProperties properties) {
        this.webClient = builder
                .baseUrl(properties.baseUrl())
                .build();
        this.properties = properties;
    }

    @Override
    public Optional<UUID> findUserIdByAppIdentityNumber(String appIdentityNumber) {
        if (properties.serviceToken() == null || properties.serviceToken().isBlank()) {
            throw new IdentityServiceUnavailableException(
                    "identity-service token not configured (set IDENTITY_SERVICE_TOKEN)", null);
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = webClient.get()
                    .uri(uri -> uri.path("/internal/user-id")
                            .queryParam("appIdentityNumber", appIdentityNumber)
                            .build())
                    .header("X-Service-Token", properties.serviceToken())
                    .retrieve()
                    // 404 = unknown identity number: not an error, just "no account".
                    .onStatus(status -> status.value() == 404, rsp -> reactor.core.publisher.Mono.empty())
                    .onStatus(HttpStatusCode::isError, rsp ->
                            rsp.bodyToMono(String.class)
                                    .map(b -> new IdentityServiceUnavailableException(
                                            "identity-service returned " + rsp.statusCode() + ": " + b, null)))
                    .bodyToMono(Map.class)
                    .block(properties.timeout());
            if (response == null || response.get("userId") == null) {
                return Optional.empty();
            }
            return Optional.of(UUID.fromString(response.get("userId").toString()));
        } catch (IdentityServiceUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IdentityServiceUnavailableException("identity-service lookup failed: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean isAccountRevoked(UUID userId) {
        if (properties.serviceToken() == null || properties.serviceToken().isBlank()) {
            // If we cannot reach auth-service, fail-closed: treat as revoked
            // so a revoked account cannot slip through.
            log.warn("identity-service token not configured — failing closed on revocation check for user={}", userId);
            return true;
        }
        try {
            Boolean revoked = webClient.get()
                    .uri("/internal/accounts/{userId}/revoked", userId)
                    .header("X-Service-Token", properties.serviceToken())
                    .retrieve()
                    // 404 = account not found: not revoked.
                    .onStatus(status -> status.value() == 404, rsp -> reactor.core.publisher.Mono.empty())
                    .onStatus(org.springframework.http.HttpStatusCode::isError, rsp ->
                            rsp.bodyToMono(String.class)
                                    .map(b -> new IdentityServiceUnavailableException(
                                            "identity-service returned " + rsp.statusCode() + ": " + b, null)))
                    .bodyToMono(Map.class)
                    // Empty body (404 case) means not revoked.
                    .map(response -> Boolean.TRUE.equals(response.get("revoked")))
                    .defaultIfEmpty(false)
                    .block(properties.timeout());
            return Boolean.TRUE.equals(revoked);
        } catch (IdentityServiceUnavailableException e) {
            log.error("Revocation check failed for user={}: {}", userId, e.getMessage());
            return true; // fail-closed
        } catch (RuntimeException e) {
            log.error("Revocation check failed for user={}: {}", userId, e.getMessage());
            return true; // fail-closed
        }
    }

    @Override
    public VerificationResult verify(String appIdentityNumber, String fullName, String selfieRef) {
        if (properties.serviceToken() == null || properties.serviceToken().isBlank()) {
            throw new IdentityServiceUnavailableException(
                    "identity-service token not configured (set IDENTITY_SERVICE_TOKEN)", null);
        }

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = webClient.post()
                    .uri("/identity/verify")
                    .header("X-Service-Token", properties.serviceToken())
                    .header("Content-Type", "application/json")
                    .bodyValue(Map.of(
                            "appIdentityNumber", appIdentityNumber,
                            "fullName", fullName,
                            "selfieRef", selfieRef))
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, rsp ->
                            rsp.bodyToMono(String.class)
                                    .map(b -> new IdentityServiceUnavailableException(
                                            "identity-service returned "
                                                    + rsp.statusCode() + ": " + b, null)))
                    .bodyToMono(Map.class)
                    .block(properties.timeout());

            if (response == null) {
                throw new IdentityServiceUnavailableException(
                        "identity-service returned empty response", null);
            }

            Object decisionRaw = response.get("decision");
            Object nameMatchRaw = response.get("nameMatch");
            Object messageRaw = response.get("message");

            if (decisionRaw == null) {
                throw new IdentityServiceUnavailableException(
                        "identity-service response missing 'decision' field", null);
            }

            Decision decision;
            try {
                decision = Decision.valueOf(decisionRaw.toString());
            } catch (IllegalArgumentException e) {
                throw new IdentityServiceUnavailableException(
                        "identity-service returned unknown decision: " + decisionRaw, e);
            }

            boolean nameMatch = Boolean.TRUE.equals(nameMatchRaw);
            String message = messageRaw == null ? "" : messageRaw.toString();

            log.debug("Identity verification result: decision={} nameMatch={}", decision, nameMatch);
            return new VerificationResult(decision, nameMatch, message);

        } catch (IdentityServiceUnavailableException e) {
            throw e; // re-throw, already typed
        } catch (RuntimeException e) {
            throw new IdentityServiceUnavailableException(
                    "identity-service call failed: " + e.getMessage(), e);
        }
    }
}
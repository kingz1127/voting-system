package com.votingapp.tally.client.impl;

import com.votingapp.tally.client.ElectionServiceClient;
import com.votingapp.tally.config.ElectionServiceProperties;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;
import java.util.UUID;

@Component
public class ElectionServiceClientImpl implements ElectionServiceClient {

    private final WebClient webClient;
    private final ElectionServiceProperties properties;

    public ElectionServiceClientImpl(WebClient.Builder builder, ElectionServiceProperties properties) {
        this.webClient = builder.baseUrl(properties.baseUrl()).build();
        this.properties = properties;
    }

    @Override
    public boolean isElectionClosed(UUID electionCycleId) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = webClient.get()
                    .uri("/elections/{id}", electionCycleId)
                    .header("X-User-Id", "00000000-0000-0000-0000-000000000000")
                    .header("X-User-Role", "VOTER")
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, rsp ->
                            rsp.bodyToMono(String.class).map(b -> new ElectionServiceUnavailableException(
                                    "election-service returned " + rsp.statusCode(), null)))
                    .bodyToMono(Map.class)
                    .block(properties.timeout());

            if (response == null) {
                throw new ElectionServiceUnavailableException("empty response", null);
            }
            Object status = response.get("status");
            return "CLOSED".equals(status);
        } catch (ElectionServiceUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ElectionServiceUnavailableException(
                    "election-service call failed: " + e.getMessage(), e);
        }
    }
}
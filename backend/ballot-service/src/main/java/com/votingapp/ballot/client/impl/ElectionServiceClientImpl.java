package com.votingapp.ballot.client.impl;

import com.votingapp.ballot.client.ElectionServiceClient;
import com.votingapp.ballot.config.ElectionServiceProperties;
import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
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
    public List<OfficeSnapshot> getOfficesByElectionCycle(UUID electionCycleId) {
        try {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> response = webClient.get()
                    .uri(uri -> uri.path("/offices")
                            .queryParam("electionCycleId", electionCycleId.toString())
                            .build())
                    .header("X-User-Id", "00000000-0000-0000-0000-000000000000")
                    .header("X-User-Role", "VOTER")
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, rsp ->
                            rsp.bodyToMono(String.class).map(b -> new ElectionServiceUnavailableException(
                                    "election-service returned " + rsp.statusCode(), null)))
                    .bodyToMono(List.class)
                    .block(properties.timeout());

            if (response == null) {
                throw new ElectionServiceUnavailableException("election-service returned empty response", null);
            }

            return response.stream()
                    .map(m -> new OfficeSnapshot(
                            UUID.fromString((String) m.get("id")),
                            UUID.fromString((String) m.get("electionCycleId")),
                            OfficeType.valueOf((String) m.get("type")),
                            JurisdictionLevel.valueOf((String) m.get("jurisdictionLevel")),
                            (String) m.get("jurisdictionValue")))
                    .toList();
        } catch (ElectionServiceUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ElectionServiceUnavailableException(
                    "election-service call failed: " + e.getMessage(), e);
        }
    }

    @Override
    public List<CandidateSnapshot> getCandidatesByOffice(UUID officeId) {
        try {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> response = webClient.get()
                    .uri(uri -> uri.path("/candidates")
                            .queryParam("officeId", officeId.toString())
                            .build())
                    .header("X-User-Id", "00000000-0000-0000-0000-000000000000")
                    .header("X-User-Role", "VOTER")
                    .retrieve()
                    .bodyToMono(List.class)
                    .block(properties.timeout());

            if (response == null) return List.of();

            return response.stream()
                    .filter(m -> "APPROVED".equalsIgnoreCase((String) m.get("status")))
                    .map(m -> new CandidateSnapshot(
                            UUID.fromString((String) m.get("id")),
                            (String) m.get("name"),
                            m.get("partyId") != null ? UUID.fromString((String) m.get("partyId")) : null,
                            (String) m.get("status")))
                    .toList();
        } catch (Exception e) {
            return List.of();
        }
    }
}
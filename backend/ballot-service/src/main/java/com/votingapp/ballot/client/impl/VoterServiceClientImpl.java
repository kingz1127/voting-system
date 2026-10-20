package com.votingapp.ballot.client.impl;

import com.votingapp.ballot.client.VoterServiceClient;
import com.votingapp.ballot.config.VoterServiceProperties;
import com.votingapp.common.enums.NigerianState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;
import java.util.UUID;

@Component
public class VoterServiceClientImpl implements VoterServiceClient {

    private static final Logger log = LoggerFactory.getLogger(VoterServiceClientImpl.class);

    private final WebClient webClient;
    private final VoterServiceProperties properties;

    public VoterServiceClientImpl(WebClient.Builder builder, VoterServiceProperties properties) {
        this.webClient = builder.baseUrl(properties.baseUrl()).build();
        this.properties = properties;
    }

    @Override
    public VoterProfileSnapshot getMyProfile(UUID voterId) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = webClient.get()
                    .uri("/voters/me")
                    .header("X-User-Id", voterId.toString())
                    .header("X-User-Role", "VOTER")
                    .retrieve()
                    .onStatus(status -> status.value() == 404, rsp -> rsp.bodyToMono(String.class).map(
                            b -> new VoterProfileNotFoundException()))
                    .onStatus(HttpStatusCode::isError, rsp ->
                            rsp.bodyToMono(String.class).map(b -> new VoterServiceUnavailableException(
                                    "voter-service returned " + rsp.statusCode(), null)))
                    .bodyToMono(Map.class)
                    .block(properties.timeout());

            if (response == null) {
                throw new VoterServiceUnavailableException("voter-service returned empty response", null);
            }

            return new VoterProfileSnapshot(
                    voterId,
                    (String) response.get("appIdentityNumber"),
                    NigerianState.valueOf((String) response.get("registeredState")),
                    (String) response.get("registeredLga"),
                    (String) response.get("registeredWard"),
                    (String) response.get("senatorialDistrict"),
                    (String) response.get("federalConstituency"),
                    (String) response.get("verificationStatus")
            );
        } catch (VoterProfileNotFoundException e) {
            return null;
        } catch (VoterServiceUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new VoterServiceUnavailableException(
                    "voter-service call failed: " + e.getMessage(), e);
        }
    }

    private static class VoterProfileNotFoundException extends RuntimeException {}
}
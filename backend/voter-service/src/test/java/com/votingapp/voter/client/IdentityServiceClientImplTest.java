package com.votingapp.voter.client;

import com.votingapp.voter.client.impl.IdentityServiceClientImpl;
import com.votingapp.voter.config.IdentityServiceProperties;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IdentityServiceClientImplTest {

    private MockWebServer server;
    private IdentityServiceClientImpl client;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        IdentityServiceProperties props = new IdentityServiceProperties(
                server.url("/").toString().replaceAll("/$", ""),
                Duration.ofSeconds(2),
                "test-service-token");
        client = new IdentityServiceClientImpl(WebClient.builder(), props);
    }

    @AfterEach
    void tearDown() throws IOException {
        server.shutdown();
    }

    @Test
    void returnsManualReviewOnNameMatch() throws Exception {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"decision\":\"MANUAL_REVIEW\",\"nameMatch\":true,\"message\":\"ok\"}"));

        IdentityServiceClient.VerificationResult result =
                client.verify("AIN-ABC", "Ada Nwosu", "selfie://x");

        assertEquals(IdentityServiceClient.Decision.MANUAL_REVIEW, result.decision());
        assertTrue(result.nameMatch());

        RecordedRequest req = server.takeRequest();
        assertEquals("POST", req.getMethod());
        assertEquals("/identity/verify", req.getPath());
        assertEquals("test-service-token", req.getHeader("X-Service-Token"));
    }

    @Test
    void returnsNameMismatch() {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"decision\":\"NAME_MISMATCH\",\"nameMatch\":false,\"message\":\"no\"}"));

        IdentityServiceClient.VerificationResult result =
                client.verify("AIN-ABC", "John Doe", "selfie://x");

        assertEquals(IdentityServiceClient.Decision.NAME_MISMATCH, result.decision());
        assertFalse(result.nameMatch());
    }

    @Test
    void returnsNotFound() {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"decision\":\"NOT_FOUND\",\"nameMatch\":false,\"message\":\"unknown AIN\"}"));

        IdentityServiceClient.VerificationResult result =
                client.verify("AIN-NOTEXIST", "Ada", "selfie://x");

        assertEquals(IdentityServiceClient.Decision.NOT_FOUND, result.decision());
    }

    @Test
    void throwsOn500() {
        server.enqueue(new MockResponse().setResponseCode(500).setBody("boom"));

        assertThrows(IdentityServiceClient.IdentityServiceUnavailableException.class,
                () -> client.verify("AIN-ABC", "Ada", "selfie://x"));
    }

    @Test
    void throwsOn401() {
        server.enqueue(new MockResponse().setResponseCode(401));
        assertThrows(IdentityServiceClient.IdentityServiceUnavailableException.class,
                () -> client.verify("AIN-ABC", "Ada", "selfie://x"));
    }

    @Test
    void throwsOnMalformedResponse() {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("not-json"));
        assertThrows(IdentityServiceClient.IdentityServiceUnavailableException.class,
                () -> client.verify("AIN-ABC", "Ada", "selfie://x"));
    }

    @Test
    void throwsOnUnknownDecision() {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"decision\":\"WEIRD\",\"nameMatch\":true}"));
        assertThrows(IdentityServiceClient.IdentityServiceUnavailableException.class,
                () -> client.verify("AIN-ABC", "Ada", "selfie://x"));
    }

    @Test
    void throwsWhenTokenNotConfigured() throws IOException {
        MockWebServer s = new MockWebServer();
        s.start();
        try {
            IdentityServiceProperties props = new IdentityServiceProperties(
                    s.url("/").toString().replaceAll("/$", ""),
                    Duration.ofSeconds(2),
                    "");
            IdentityServiceClientImpl c = new IdentityServiceClientImpl(
                    WebClient.builder(), props);

            assertThrows(IdentityServiceClient.IdentityServiceUnavailableException.class,
                    () -> c.verify("AIN-ABC", "Ada", "selfie://x"));
        } finally {
            s.shutdown();
        }
    }
}
package com.votingapp.candidate.client;

import com.votingapp.candidate.client.impl.AuthServiceClientImpl;
import com.votingapp.candidate.config.AuthServiceProperties;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceClientImplTest {

    private MockWebServer server;
    private AuthServiceClientImpl client;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();

        AuthServiceProperties properties = new AuthServiceProperties(
                server.url("/").toString().replaceAll("/$", ""),
                Duration.ofSeconds(2));
        client = new AuthServiceClientImpl(WebClient.builder(), properties);
    }

    @AfterEach
    void tearDown() throws IOException {
        server.shutdown();
    }

    @Test
    void returnsTrueOnHasScopeTrue() throws Exception {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"hasScope\": true}"));

        UUID adminId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();

        assertTrue(client.hasOfficeScope(adminId, officeId));

        RecordedRequest req = server.takeRequest();
        assertEquals("GET", req.getMethod());
        assertTrue(req.getPath().startsWith(
                "/admin/assignments/" + adminId + "/has-scope"));
        assertTrue(req.getPath().contains("scopeType=OFFICE"));
        assertTrue(req.getPath().contains("scopeValue=" + officeId));
    }

    @Test
    void returnsFalseOnHasScopeFalse() {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"hasScope\": false}"));

        assertFalse(client.hasOfficeScope(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void returnsFalseOn500() {
        server.enqueue(new MockResponse().setResponseCode(500).setBody("boom"));
        assertFalse(client.hasOfficeScope(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void returnsFalseOn404() {
        // Simulates the pre-Batch-4.7 state where the endpoint does not exist.
        server.enqueue(new MockResponse().setResponseCode(404));
        assertFalse(client.hasOfficeScope(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void returnsFalseOnMalformedResponse() {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("not-json"));

        assertFalse(client.hasOfficeScope(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void returnsFalseOnMissingField() {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{}"));

        assertFalse(client.hasOfficeScope(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void returnsFalseOnNullArgs() {
        assertFalse(client.hasOfficeScope(null, UUID.randomUUID()));
        assertFalse(client.hasOfficeScope(UUID.randomUUID(), null));
    }

    @Test
    void returnsFalseOnTimeout() {
        // Enqueue a response that is slow enough to trigger the 2s timeout.
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"hasScope\": true}")
                .setBodyDelay(3, java.util.concurrent.TimeUnit.SECONDS));

        assertFalse(client.hasOfficeScope(UUID.randomUUID(), UUID.randomUUID()));
    }
}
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

    private static final String TEST_TOKEN = "test-service-token-at-least-32-characters";

    private MockWebServer server;
    private AuthServiceClientImpl client;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();

        AuthServiceProperties properties = new AuthServiceProperties(
                server.url("/").toString().replaceAll("/$", ""),
                Duration.ofSeconds(2),
                TEST_TOKEN
        );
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
        assertEquals(TEST_TOKEN, req.getHeader("X-Service-Token"));
        assertTrue(req.getPath().startsWith("/internal/has-scope"));
        assertTrue(req.getPath().contains("adminId=" + adminId));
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
    void returnsFalseWhenTokenNotConfigured() {
        AuthServiceProperties noTokenProps = new AuthServiceProperties(
                server.url("/").toString().replaceAll("/$", ""),
                Duration.ofSeconds(2),
                null
        );
        AuthServiceClientImpl unauthenticatedClient =
                new AuthServiceClientImpl(WebClient.builder(), noTokenProps);

        assertFalse(unauthenticatedClient.hasOfficeScope(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void returnsFalseOn500() {
        server.enqueue(new MockResponse().setResponseCode(500).setBody("boom"));
        assertFalse(client.hasOfficeScope(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void returnsFalseOn404() {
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
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"hasScope\": true}")
                .setBodyDelay(3, java.util.concurrent.TimeUnit.SECONDS));

        assertFalse(client.hasOfficeScope(UUID.randomUUID(), UUID.randomUUID()));
    }
}
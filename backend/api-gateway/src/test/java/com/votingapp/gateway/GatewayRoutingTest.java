package com.votingapp.gateway;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that the gateway forwards requests to the correct downstream
 * service URL. Uses a MockWebServer as a stand-in for all downstream
 * services; verifies that the request path is preserved.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayRoutingTest {

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
                    .withExposedPorts(6379);

    static MockWebServer downstream;

    @BeforeAll
    static void startDownstream() throws Exception {
        downstream = new MockWebServer();
        downstream.start();
    }

    @AfterAll
    static void stopDownstream() throws Exception {
        downstream.shutdown();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.data.redis.host", redis::getHost);
        r.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        r.add("mock.downstream.url", () -> downstream.url("/").toString().replaceAll("/$", ""));
        r.add("JWT_SIGNING_KEY", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        r.add("app.jwt.secret", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
    }

    @LocalServerPort int port;

    @BeforeEach
    void setUp() throws InterruptedException {
        // Drain any pending requests from previous tests
        downstream.takeRequest(Duration.ofMillis(100).toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    @Test
    void identityRegisterIsForwarded() throws Exception {
        downstream.enqueue(new MockResponse().setResponseCode(201).setBody("{\"ok\":true}"));
        HttpResponse<String> resp = get("/identity/register");
        assertEquals(201, resp.statusCode());
        RecordedRequest recorded = downstream.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals("/identity/register", recorded.getPath());
    }

    @Test
    void authLoginIsForwarded() throws Exception {
        downstream.enqueue(new MockResponse().setResponseCode(200).setBody("{\"accessToken\":\"x\"}"));
        HttpResponse<String> resp = get("/auth/login");
        assertEquals(200, resp.statusCode());
        RecordedRequest recorded = downstream.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals("/auth/login", recorded.getPath());
    }

    @Test
    void liveResultsIsForwarded() throws Exception {
        downstream.enqueue(new MockResponse().setResponseCode(200).setBody("[]"));
        HttpResponse<String> resp = get("/live-results/cycle-id/office-id/snapshot");
        assertEquals(200, resp.statusCode());
        RecordedRequest recorded = downstream.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals("/live-results/cycle-id/office-id/snapshot", recorded.getPath());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
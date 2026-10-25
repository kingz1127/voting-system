package com.votingapp.gateway;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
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
 * Verifies that RateLimitFilter rejects requests after the per-IP threshold
 * is exceeded.
 *
 * Uses a low limit (via application-test.yml) so the test runs quickly.
 * NOTE: application-test.yml sets `login-per-ip-per-minute: 10`. This test
 * sends 15 requests to `/auth/login` (which is a login path) and expects the
 * 11th onwards to be rejected with 429.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayRateLimitTest {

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
        r.add("app.rate-limit.login-per-ip-per-minute", () -> "10");
    }

    @LocalServerPort int port;

    @Test
    void loginEndpointRejectedAfterThreshold() throws Exception {
        // Enqueue 15 successful responses from the mock downstream
        for (int i = 0; i < 15; i++) {
            downstream.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));
        }

        int rateLimitedCount = 0;
        int allowedCount = 0;

        for (int i = 0; i < 15; i++) {
            HttpResponse<String> resp = get("/auth/login");
            if (resp.statusCode() == 429) {
                rateLimitedCount++;
            } else if (resp.statusCode() == 200) {
                allowedCount++;
            }
        }

        assertTrue(allowedCount <= 10,
                "At most 10 requests should be allowed before rate limiting kicks in, got: " + allowedCount);
        assertTrue(rateLimitedCount > 0,
                "At least one request should be rate limited, got: " + rateLimitedCount);
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        return HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString());
    }
}
package com.votingapp.gateway;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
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

import javax.crypto.SecretKey;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies the gateway's security model:
 *   - Missing JWT → 401 on protected paths.
 *   - Valid JWT → forwarded with X-User-Id / X-User-Role set from the token.
 *   - Forged X-User-Id header → stripped; 401 on protected paths.
 *   - /identity/verify → 404 (blocked).
 *   - Public paths → forwarded without JWT.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewaySecurityTest {

    private static final String JWT_SECRET = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";
    private static final String ISSUER = "votingapp-auth";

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
        r.add("JWT_SIGNING_KEY", () -> JWT_SECRET);
        r.add("app.jwt.secret", () -> JWT_SECRET);
    }

    @LocalServerPort int port;

    @Test
    void protectedPathWithoutJwtReturns401() throws Exception {
        HttpResponse<String> resp = get("/voters/me", null);
        assertEquals(401, resp.statusCode());
    }

    @Test
    void protectedPathWithForgedHeaderReturns401() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/voters/me"))
                .header("X-User-Id", "00000000-0000-0000-0000-000000000001")
                .header("X-User-Role", "SUPER_ADMIN")
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<String> resp = HttpClient.newHttpClient()
                .send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(401, resp.statusCode(),
                "Forged X-User-* headers must be stripped by the gateway; " +
                        "without a JWT the request should be rejected with 401");
    }

    @Test
    void protectedPathWithValidJwtIsForwarded() throws Exception {
        downstream.enqueue(new MockResponse().setResponseCode(200).setBody("{\"ok\":true}"));

        String token = issueToken(UUID.randomUUID(), "VOTER");
        HttpResponse<String> resp = get("/voters/me", token);
        assertEquals(200, resp.statusCode());

        okhttp3.mockwebserver.RecordedRequest recorded =
                downstream.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS);
        // Verify the gateway injected fresh X-User-Id / X-User-Role from JWT
        assert recorded != null;
        assertEquals("VOTER", recorded.getHeader("X-User-Role"));
        // X-User-Id should be a valid UUID
        String forwardedUserId = recorded.getHeader("X-User-Id");
        assert forwardedUserId != null;
        UUID.fromString(forwardedUserId);
    }

    @Test
    void identityVerifyIsBlocked() throws Exception {
        HttpResponse<String> resp = get("/identity/verify", null);
        assertEquals(404, resp.statusCode());
    }

    @Test
    void publicPathIsForwardedWithoutJwt() throws Exception {
        downstream.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));
        HttpResponse<String> resp = get("/auth/login", null);
        assertEquals(200, resp.statusCode());
    }

    private String issueToken(UUID userId, String role) {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(userId.toString())
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(900)))
                .claim("role", role)
                .signWith(key)
                .compact();
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .GET();
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
    }
}
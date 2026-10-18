package com.votingapp.identity;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.identity.dto.IdentityRegistrationRequest;
import com.votingapp.identity.dto.IdentityRegistrationResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end integration test: starts a real PostgreSQL container, boots the
 * full Spring context, runs Flyway, and exercises POST /identity/register
 * via HTTP.
 *
 * This test catches:
 *   - Flyway migration errors
 *   - JPA entity / schema mismatches
 *   - application.yml misconfiguration
 *   - Serialization / deserialization problems
 *   - Controller wiring problems
 *
 * It requires Docker to be running. If Docker is not available, the test
 * fails loudly. We deliberately do not skip integration tests that verify
 * critical paths.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IdentityRegistrationIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("identity")
                    .withUsername("voting")
                    .withPassword("voting");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @LocalServerPort
    int port;

    @Autowired
    TestRestTemplate restTemplate;

    @Test
    void registersEligibleApplicantOverHttp() {
        IdentityRegistrationRequest request = new IdentityRegistrationRequest(
                "Integration Test Person",
                LocalDate.of(1990, 5, 10),
                NigerianState.LAGOS,
                "Ikeja",
                NigerianState.LAGOS,
                "integration@example.com",
                "selfie://integration"
        );

        ResponseEntity<IdentityRegistrationResponse> response = restTemplate.postForEntity(
                "http://localhost:" + port + "/identity/register",
                request,
                IdentityRegistrationResponse.class
        );

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertNotNull(response.getBody().appIdentityNumber());
        assertTrue(response.getBody().appIdentityNumber().startsWith("AIN-"),
                "expected AIN- prefix, got: " + response.getBody().appIdentityNumber());
        assertEquals("ACTIVE", response.getBody().status());
    }

    @Test
    void rejectsApplicantUnderEighteenOverHttp() {
        IdentityRegistrationRequest request = new IdentityRegistrationRequest(
                "Too Young",
                LocalDate.now().minusYears(15),
                NigerianState.LAGOS,
                "Ikeja",
                NigerianState.LAGOS,
                "young@example.com",
                "selfie://young"
        );

        ResponseEntity<String> response = restTemplate.postForEntity(
                "http://localhost:" + port + "/identity/register",
                request,
                String.class
        );

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().toLowerCase().contains("age"),
                "expected age-related error, body was: " + response.getBody());
    }

    @Test
    void rejectsInvalidRequestBody() {
        ResponseEntity<String> response = restTemplate.postForEntity(
                "http://localhost:" + port + "/identity/register",
                "{}",
                String.class
        );

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }
}
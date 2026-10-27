package com.votingapp.identity;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.identity.dto.IdentityRegistrationRequest;
import com.votingapp.identity.dto.IdentityRegistrationResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EmbeddedKafka(partitions = 1, topics = {"notification.requested"})
@ActiveProfiles("test")
class IdentityRegistrationIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("identity")
                    .withUsername("voting")
                    .withPassword("voting");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @LocalServerPort int port;
    @Autowired TestRestTemplate restTemplate;

    @Test
    void registersEligibleApplicantOverHttp() {
        IdentityRegistrationRequest request = new IdentityRegistrationRequest(
                "Integration Test Person",
                LocalDate.of(1990, 5, 10),
                NigerianState.LAGOS,
                "Ikeja",
                NigerianState.LAGOS,
                "integration-" + java.util.UUID.randomUUID() + "@example.com",
                "selfie://integration"
        );

        ResponseEntity<IdentityRegistrationResponse> response = restTemplate.postForEntity(
                url(), request, IdentityRegistrationResponse.class);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertNotNull(response.getBody().appIdentityNumber());
        assertTrue(response.getBody().appIdentityNumber().startsWith("AIN-"));
        assertEquals("PENDING_EMAIL_VERIFICATION", response.getBody().status());
    }

    @Test
    void rejectsApplicantUnderEighteenOverHttp() {
        IdentityRegistrationRequest request = new IdentityRegistrationRequest(
                "Too Young " + java.util.UUID.randomUUID(),
                LocalDate.now().minusYears(15),
                NigerianState.LAGOS, "Ikeja", NigerianState.LAGOS,
                "young-" + java.util.UUID.randomUUID() + "@example.com",
                "selfie://young"
        );

        ResponseEntity<String> response = restTemplate.postForEntity(url(), request, String.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        // Note: the client message is now generic ("The request is invalid").
        // The domain reason is logged server-side.
    }

    @Test
    void rejectsInvalidRequestBody() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>("{}", headers);

        ResponseEntity<String> response = restTemplate.postForEntity(
                url(), entity, String.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    private String url() {
        return "http://localhost:" + port + "/identity/register";
    }
}
package com.votingapp.candidate.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.candidate.client.AuthServiceClient;
import com.votingapp.candidate.repository.CandidateRepository;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class CandidateControllerTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("candidate")
                    .withUsername("voting")
                    .withPassword("voting");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired CandidateRepository candidates;

    @MockBean
    AuthServiceClient authClient;

    @BeforeEach
    void setUp() {
        candidates.deleteAll();
    }

    @Test
    void createRequiresAdmin() throws Exception {
        mockMvc.perform(post("/candidates")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isForbidden());
    }

    @Test
    void createFailsWhenAdminNotScoped() throws Exception {
        when(authClient.hasOfficeScope(any(), any())).thenReturn(false);

        mockMvc.perform(post("/candidates")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isConflict());
    }

    @Test
    void createSucceedsWhenAdminScoped() throws Exception {
        when(authClient.hasOfficeScope(any(), any())).thenReturn(true);

        mockMvc.perform(post("/candidates")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void createRejectsDuplicate() throws Exception {
        when(authClient.hasOfficeScope(any(), any())).thenReturn(true);

        String payload = body();
        mockMvc.perform(post("/candidates")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/candidates")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict());
    }

    @Test
    void listRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/candidates").param("officeId", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listReturnsCandidates() throws Exception {
        when(authClient.hasOfficeScope(any(), any())).thenReturn(true);
        String payload = body();
        mockMvc.perform(post("/candidates")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        UUID officeId = UUID.fromString(
                objectMapper.readTree(payload).get("officeId").asText());
        mockMvc.perform(get("/candidates?officeId=" + officeId)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    private String body() throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "name", "Ada Nwosu",
                "partyId", UUID.randomUUID().toString(),
                "officeId", UUID.randomUUID().toString(),
                "electionCycleId", UUID.randomUUID().toString(),
                "jurisdictionValue", "NG/LA",
                "photoRef", "photo://x",
                "manifesto", "manifesto text"));
    }
}
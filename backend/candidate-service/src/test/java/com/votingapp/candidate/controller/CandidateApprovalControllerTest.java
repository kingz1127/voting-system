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
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class CandidateApprovalControllerTest {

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
        when(authClient.hasOfficeScope(any(), any())).thenReturn(true);
    }

    @Test
    void approveRequiresSuperAdmin() throws Exception {
        UUID id = createCandidate();

        mockMvc.perform(post("/candidates/" + id + "/approve")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void approveSucceeds() throws Exception {
        UUID id = createCandidate();
        UUID approver = UUID.randomUUID();

        mockMvc.perform(post("/candidates/" + id + "/approve")
                        .header("X-User-Id", approver.toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approvedByAdminId").value(approver.toString()));
    }

    @Test
    void approveAgainReturnsConflict() throws Exception {
        UUID id = createCandidate();
        UUID approver = UUID.randomUUID();

        mockMvc.perform(post("/candidates/" + id + "/approve")
                        .header("X-User-Id", approver.toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/candidates/" + id + "/approve")
                        .header("X-User-Id", approver.toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectRequiresReason() throws Exception {
        UUID id = createCandidate();
        UUID approver = UUID.randomUUID();

        mockMvc.perform(post("/candidates/" + id + "/reject")
                        .header("X-User-Id", approver.toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", ""))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectSucceeds() throws Exception {
        UUID id = createCandidate();
        UUID approver = UUID.randomUUID();

        mockMvc.perform(post("/candidates/" + id + "/reject")
                        .header("X-User-Id", approver.toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Missing documents"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Missing documents"));
    }

    private UUID createCandidate() throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "name", "Candidate " + UUID.randomUUID().toString().substring(0, 8),
                "partyId", UUID.randomUUID().toString(),
                "officeId", UUID.randomUUID().toString(),
                "electionCycleId", UUID.randomUUID().toString(),
                "jurisdictionValue", "NG/LA",
                "photoRef", "photo://x",
                "manifesto", "manifesto text"));
        MvcResult result = mockMvc.perform(post("/candidates")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();
        Map<?, ?> body = objectMapper.readValue(
                result.getResponse().getContentAsString(), Map.class);
        return UUID.fromString((String) body.get("id"));
    }
}
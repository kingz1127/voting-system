package com.votingapp.voter.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.enums.NigerianState;
import com.votingapp.common.enums.UserRole;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.repository.VoterProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class VoterVerificationControllerTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("voter")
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
    @Autowired VoterProfileRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void pendingReviewRequiresAdmin() throws Exception {
        mockMvc.perform(get("/voters/pending-review")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name()))
                .andExpect(status().isForbidden());
    }

    @Test
    void pendingReviewReturnsPendingProfiles() throws Exception {
        repository.saveAndFlush(makePending("voter1"));

        mockMvc.perform(get("/voters/pending-review")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void approveTransitionsToApproved() throws Exception {
        VoterProfile profile = repository.saveAndFlush(makePending("voter1"));
        UUID adminId = UUID.randomUUID();

        mockMvc.perform(post("/voters/" + profile.getId() + "/decision")
                        .header("X-User-Id", adminId.toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "APPROVE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("APPROVED"));
    }

    @Test
    void rejectRequiresReason() throws Exception {
        VoterProfile profile = repository.saveAndFlush(makePending("voter1"));

        mockMvc.perform(post("/voters/" + profile.getId() + "/decision")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "REJECT",
                                "reason", ""))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectTransitionsToRejected() throws Exception {
        VoterProfile profile = repository.saveAndFlush(makePending("voter1"));

        mockMvc.perform(post("/voters/" + profile.getId() + "/decision")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "REJECT",
                                "reason", "Invalid documents"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Invalid documents"));
    }

    @Test
    void doubleDecideReturnsConflict() throws Exception {
        VoterProfile profile = repository.saveAndFlush(makePending("voter1"));
        UUID adminId = UUID.randomUUID();

        mockMvc.perform(post("/voters/" + profile.getId() + "/decision")
                        .header("X-User-Id", adminId.toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decision", "APPROVE"))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/voters/" + profile.getId() + "/decision")
                        .header("X-User-Id", adminId.toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decision", "APPROVE"))))
                .andExpect(status().isConflict());
    }

    private VoterProfile makePending(String seed) {
        return new VoterProfile(
                UUID.randomUUID(),
                "AIN-" + seed + UUID.randomUUID().toString().substring(0, 8),
                "Test " + seed,
                NigerianState.LAGOS, "Ikeja", "Ward 5",
                Instant.now());
    }
}
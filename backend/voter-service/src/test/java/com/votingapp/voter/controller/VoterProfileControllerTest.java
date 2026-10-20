package com.votingapp.voter.controller;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.common.enums.UserRole;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.VoterProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.test.web.servlet.MvcResult;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class VoterProfileControllerTest {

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
    @Autowired VoterProfileRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void meRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/voters/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meRejectsAdminRole() throws Exception {
        mockMvc.perform(get("/voters/me")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name()))
                .andExpect(status().isForbidden());
    }

    @Test
    void meReturnsCallersOwnProfile() throws Exception {
        UUID userId = UUID.randomUUID();
        repository.saveAndFlush(new VoterProfile(
                userId, "AIN-ABC123", "Ada Nwosu",
                NigerianState.LAGOS, "Ikeja", "Ward 5",
                Instant.now()));

        mockMvc.perform(get("/voters/me")
                        .header("X-User-Id", userId.toString())
                        .header("X-User-Role", UserRole.VOTER.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ada Nwosu"))
                .andExpect(jsonPath("$.registeredState").value("LAGOS"))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING_VERIFICATION"));
    }

    @Test
    void meReturnsNotFoundIfNoProfile() throws Exception {
        MvcResult result = mockMvc.perform(get("/voters/me")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name()))
                .andReturn();

        System.out.println("=== STATUS: " + result.getResponse().getStatus());
        System.out.println("=== BODY: " + result.getResponse().getContentAsString());
        System.out.println("=== EXCEPTION: " + result.getResolvedException());

        assertEquals(404, result.getResponse().getStatus());
    }

}
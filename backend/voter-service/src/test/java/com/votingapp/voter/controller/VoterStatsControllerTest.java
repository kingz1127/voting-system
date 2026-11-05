package com.votingapp.voter.controller;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.common.enums.UserRole;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.repository.VoterProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class VoterStatsControllerTest {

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
    void statsRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/voters/stats").param("state", "LAGOS"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void statsReturnsCounts() throws Exception {
        // Two approved voters, one pending, all in Lagos
        VoterProfile approved1 = repository.saveAndFlush(makeProfile(NigerianState.LAGOS));
        approved1.approve(UUID.randomUUID(), "VTR-2027-00000001", Instant.now());
        repository.saveAndFlush(approved1);

        VoterProfile approved2 = repository.saveAndFlush(makeProfile(NigerianState.LAGOS));
        approved2.approve(UUID.randomUUID(), "VTR-2027-00000002", Instant.now());
        repository.saveAndFlush(approved2);

        repository.saveAndFlush(makeProfile(NigerianState.LAGOS)); // pending

        mockMvc.perform(get("/voters/stats").param("state", "LAGOS")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registeredCount").value(3))
                .andExpect(jsonPath("$.approvedCount").value(2))
                .andExpect(jsonPath("$.votedCount").value(0));
    }

    @Test
    void statsFiltersByLga() throws Exception {
        VoterProfile p = repository.saveAndFlush(makeProfile(NigerianState.LAGOS));
        p.approve(UUID.randomUUID(), "VTR-2027-00000003", Instant.now());
        repository.saveAndFlush(p);

        mockMvc.perform(get("/voters/stats").param("state", "LAGOS").param("lga", "Ikeja")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lga").value("Ikeja"))
                .andExpect(jsonPath("$.approvedCount").value(1));
    }

    private VoterProfile makeProfile(NigerianState state) {
        return new VoterProfile(
                UUID.randomUUID(),
                "AIN-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase(),
                "Test Voter",
                state, "Ikeja", "Ward 5",
                Instant.now());
    }
}
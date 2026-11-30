package com.votingapp.tally.controller;

import com.votingapp.common.enums.UserRole;
import com.votingapp.tally.entity.TallyEntry;
import com.votingapp.tally.repository.ProcessedBallotRepository;
import com.votingapp.tally.repository.TallyEntryRepository;
import com.votingapp.tally.service.HashChainService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Instant;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=localhost:9092",
        "app.crypto.aes-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class TallyResultControllerTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("tally")
                    .withUsername("voting")
                    .withPassword("voting");

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
                    .withExposedPorts(6379);

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
        r.add("spring.data.redis.host", redis::getHost);
        r.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @Autowired MockMvc mockMvc;
    @Autowired TallyEntryRepository tallyRepo;
    @Autowired ProcessedBallotRepository processedRepo;

    @BeforeEach
    void setUp() {
        tallyRepo.deleteAll();
        processedRepo.deleteAll();
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/tally/" + UUID.randomUUID())
                        .param("electionCycleId", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsEmptyTallyForNoVotes() throws Exception {
        UUID officeId = UUID.randomUUID();
        UUID cycleId = UUID.randomUUID();

        mockMvc.perform(get("/tally/" + officeId)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name())
                        .param("electionCycleId", cycleId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.officeId").value(officeId.toString()))
                .andExpect(jsonPath("$.candidates").isArray())
                .andExpect(jsonPath("$.candidates.length()").value(0));
    }

    @Test
    void returnsTallyWithOneVote() throws Exception {
        UUID officeId = UUID.randomUUID();
        UUID cycleId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        String hash = new com.votingapp.tally.service.impl.HashChainServiceImpl()
                .computeHash(cycleId, officeId, candidateId, 1L, HashChainService.GENESIS_HASH);
        tallyRepo.saveAndFlush(new TallyEntry(
                cycleId, officeId, candidateId, 1L,
                HashChainService.GENESIS_HASH, hash, 1L, Instant.now()));

        mockMvc.perform(get("/tally/" + officeId)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name())
                        .param("electionCycleId", cycleId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates.length()").value(1))
                .andExpect(jsonPath("$.candidates[0].candidateId").value(candidateId.toString()))
                .andExpect(jsonPath("$.candidates[0].count").value(1));
    }

    @Test
    void exportReturnsChainEntries() throws Exception {
        UUID officeId = UUID.randomUUID();
        UUID cycleId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        String hash = new com.votingapp.tally.service.impl.HashChainServiceImpl()
                .computeHash(cycleId, officeId, candidateId, 1L, HashChainService.GENESIS_HASH);
        tallyRepo.saveAndFlush(new TallyEntry(
                cycleId, officeId, candidateId, 1L,
                HashChainService.GENESIS_HASH, hash, 1L, Instant.now()));

        mockMvc.perform(get("/tally/" + officeId + "/export")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name())
                        .param("electionCycleId", cycleId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries.length()").value(1))
                .andExpect(jsonPath("$.entries[0].sequenceNumber").value(1))
                .andExpect(jsonPath("$.entries[0].previousHash").value(HashChainService.GENESIS_HASH));
    }

    @Test
    void exportRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/tally/" + UUID.randomUUID() + "/export")
                        .param("electionCycleId", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized());
    }
}
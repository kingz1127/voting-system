package com.votingapp.election.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.enums.UserRole;
import com.votingapp.election.entity.ElectionCycle;
import com.votingapp.election.repository.ElectionCycleRepository;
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
class ElectionCycleControllerTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("election")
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
    @Autowired ElectionCycleRepository cycles;

    @BeforeEach
    void seed() {
        cycles.deleteAll();
    }

    @Test
    void createRejectsAnonymousReturns401() throws Exception {
        mockMvc.perform(post("/elections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCycleBody()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createRejectsVoterReturns403() throws Exception {
        mockMvc.perform(post("/elections")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCycleBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void createSucceedsForSuperAdmin() throws Exception {
        mockMvc.perform(post("/elections")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCycleBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SCHEDULED"));
    }

    @Test
    void createRejectsEndBeforeStart() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "year", 2027,
                "startDateTime", "2027-06-01T00:00:00Z",
                "endDateTime", "2027-05-01T00:00:00Z"));

        mockMvc.perform(post("/elections")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void forceCloseRequiresReason() throws Exception {
        // First create a cycle
        UUID cycleId = createCycle();

        mockMvc.perform(post("/elections/" + cycleId + "/force-close")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", ""))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void forceCloseSucceeds() throws Exception {
        UUID cycleId = createCycle();
        UUID closer = UUID.randomUUID();

        mockMvc.perform(post("/elections/" + cycleId + "/force-close")
                        .header("X-User-Id", closer.toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Security incident"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedBy").value(closer.toString()))
                .andExpect(jsonPath("$.closeReason").value("Security incident"))
                .andExpect(jsonPath("$.closureKind").value("FORCED"));
    }

    @Test
    void forceCloseOnClosedReturns409() throws Exception {
        UUID cycleId = createCycle();
        UUID superAdmin = UUID.randomUUID();
        String headers = UserRole.SUPER_ADMIN.name();

        // First close
        mockMvc.perform(post("/elections/" + cycleId + "/force-close")
                        .header("X-User-Id", superAdmin.toString())
                        .header("X-User-Role", headers)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "first"))))
                .andExpect(status().isOk());

        // Second close should conflict
        mockMvc.perform(post("/elections/" + cycleId + "/force-close")
                        .header("X-User-Id", superAdmin.toString())
                        .header("X-User-Role", headers)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "second"))))
                .andExpect(status().isConflict());
    }

    @Test
    void listRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/elections"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listReturnsCyclesForAuthenticated() throws Exception {
        createCycle();

        mockMvc.perform(get("/elections")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1));
    }

    // ---------- helpers ----------

    private String createCycleBody() {
        try {
            return objectMapper.writeValueAsString(Map.of(
                    "year", 2027,
                    "startDateTime", "2027-06-01T00:00:00Z",
                    "endDateTime", "2027-06-15T00:00:00Z"));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private UUID createCycle() throws Exception {
        MvcResult result = mockMvc.perform(post("/elections")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCycleBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<?, ?> body = objectMapper.readValue(
                result.getResponse().getContentAsString(), Map.class);
        return UUID.fromString((String) body.get("id"));
    }
}
package com.votingapp.election.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;
import com.votingapp.common.enums.UserRole;
import com.votingapp.election.repository.ElectionCycleRepository;
import com.votingapp.election.repository.OfficeRepository;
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

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class OfficeControllerTest {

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
    @Autowired OfficeRepository offices;

    @BeforeEach
    void seed() {
        offices.deleteAll();
        cycles.deleteAll();
    }

    @Test
    void createRequiresSuperAdmin() throws Exception {
        UUID cycleId = createCycle();

        mockMvc.perform(post("/offices")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(officeBody(cycleId, OfficeType.PRESIDENT, "NATIONAL", "NG")))
                .andExpect(status().isForbidden());
    }

    @Test
    void createSucceedsForSuperAdmin() throws Exception {
        UUID cycleId = createCycle();

        mockMvc.perform(post("/offices")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(officeBody(cycleId, OfficeType.PRESIDENT, "NATIONAL", "NG")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("PRESIDENT"))
                .andExpect(jsonPath("$.jurisdictionLevel").value("NATIONAL"))
                .andExpect(jsonPath("$.jurisdictionValue").value("NG"));
    }

    @Test
    void createRejectsMismatchedJurisdiction() throws Exception {
        UUID cycleId = createCycle();

        mockMvc.perform(post("/offices")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(officeBody(cycleId, OfficeType.PRESIDENT, "STATE", "NG/LA")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateOfficeReturns409() throws Exception {
        UUID cycleId = createCycle();
        String body = officeBody(cycleId, OfficeType.PRESIDENT, "NATIONAL", "NG");

        mockMvc.perform(post("/offices")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/offices")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void listByElectionCycle() throws Exception {
        UUID cycleId = createCycle();

        mockMvc.perform(post("/offices")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(officeBody(cycleId, OfficeType.PRESIDENT, "NATIONAL", "NG")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/offices?electionCycleId=" + cycleId)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void listWithoutFiltersReturns400() throws Exception {
        mockMvc.perform(get("/offices")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name()))
                .andExpect(status().isBadRequest());
    }

    private UUID createCycle() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "year", 2027,
                "startDateTime", "2027-06-01T00:00:00Z",
                "endDateTime", "2027-06-15T00:00:00Z"));
        MvcResult result = mockMvc.perform(post("/elections")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        Map<?, ?> response = objectMapper.readValue(
                result.getResponse().getContentAsString(), Map.class);
        return UUID.fromString((String) response.get("id"));
    }

    private String officeBody(UUID cycleId, OfficeType type, String level, String value) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "electionCycleId", cycleId.toString(),
                "type", type.name(),
                "jurisdictionLevel", level,
                "jurisdictionValue", value));
    }
}
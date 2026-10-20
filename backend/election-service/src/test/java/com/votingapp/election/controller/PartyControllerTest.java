package com.votingapp.election.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.enums.UserRole;
import com.votingapp.election.repository.PartyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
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
class PartyControllerTest {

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
    @Autowired PartyRepository parties;

    @BeforeEach
    void seed() {
        parties.deleteAll();
    }

    @Test
    void createRequiresSuperAdmin() throws Exception {
        mockMvc.perform(post("/parties")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("APC", "APC")))
                .andExpect(status().isForbidden());
    }

    @Test
    void createSucceeds() throws Exception {
        mockMvc.perform(post("/parties")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("All Progressives Congress", "APC")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("All Progressives Congress"))
                .andExpect(jsonPath("$.abbreviation").value("APC"));
    }

    @Test
    void duplicateReturns409() throws Exception {
        String payload = body("All Progressives Congress", "APC");
        mockMvc.perform(post("/parties")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/parties")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict());
    }

    @Test
    void listReturnsParties() throws Exception {
        mockMvc.perform(post("/parties")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.SUPER_ADMIN.name())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Party A", "PA")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/parties")
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", UserRole.VOTER.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    private String body(String name, String abbreviation) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "name", name,
                "abbreviation", abbreviation,
                "logoRef", "logo://" + abbreviation.toLowerCase()));
    }
}

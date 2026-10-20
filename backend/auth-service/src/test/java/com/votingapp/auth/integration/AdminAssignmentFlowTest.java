package com.votingapp.auth.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.AdminAssignmentRepository;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class AdminAssignmentFlowTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("auth")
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
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountRepository users;
    @Autowired AdminAssignmentRepository assignments;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired StringRedisTemplate redisTemplate;
    @Autowired Clock clock;

    private UserAccount superAdmin;
    private UserAccount admin;
    private UserAccount voter;

    @BeforeEach
    void seed() {
        assignments.deleteAll();
        users.deleteAll();
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();

        superAdmin = users.saveAndFlush(new UserAccount(
                "super1", passwordEncoder.encode("pw"), UserRole.SUPER_ADMIN,
                UserAccount.AccountStatus.ACTIVE, null, Instant.now(clock)));
        admin = users.saveAndFlush(new UserAccount(
                "admin1", passwordEncoder.encode("pw"), UserRole.ADMIN,
                UserAccount.AccountStatus.ACTIVE, null, Instant.now(clock)));
        voter = users.saveAndFlush(new UserAccount(
                "voter1", passwordEncoder.encode("pw"), UserRole.VOTER,
                UserAccount.AccountStatus.ACTIVE, null, Instant.now(clock)));
    }

    @Test
    void voterCannotAssignReturns403() throws Exception {
        String token = loginAs("voter1", "pw");

        mockMvc.perform(post("/admin/assignments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody("admin1", "office-1")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotAssignReturns403() throws Exception {
        String token = loginAs("admin1", "pw");

        mockMvc.perform(post("/admin/assignments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody("admin1", "office-1")))
                .andExpect(status().isForbidden());
    }

    @Test
    void superAdminAssignsSuccessfully() throws Exception {
        String token = loginAs("super1", "pw");

        mockMvc.perform(post("/admin/assignments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody("admin1", "office-1")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.adminLoginId").value("admin1"))
                .andExpect(jsonPath("$.scopeValue").value("office-1"));
    }

    @Test
    void duplicateAssignReturns409() throws Exception {
        String token = loginAs("super1", "pw");

        mockMvc.perform(post("/admin/assignments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody("admin1", "office-1")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/admin/assignments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody("admin1", "office-1")))
                .andExpect(status().isConflict());
    }

    @Test
    void listReturnsActiveAssignments() throws Exception {
        String token = loginAs("super1", "pw");

        mockMvc.perform(post("/admin/assignments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody("admin1", "office-1")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/admin/assignments/" + admin.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].scopeValue").value("office-1"));
    }

    @Test
    void revokeMakesAssignmentInactive() throws Exception {
        String token = loginAs("super1", "pw");

        MvcResult createResult = mockMvc.perform(post("/admin/assignments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody("admin1", "office-1")))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> created = objectMapper.readValue(
                createResult.getResponse().getContentAsString(), Map.class);
        String assignmentId = (String) created.get("id");

        mockMvc.perform(delete("/admin/assignments/" + assignmentId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/admin/assignments/" + admin.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ---------- helpers ----------

    private String loginAs(String loginId, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "loginId", loginId,
                                "password", password,
                                "deviceId", "test-device",
                                "forceLogout", false))))
                .andExpect(status().isOk())
                .andReturn();
        Map<String, Object> body = objectMapper.readValue(
                result.getResponse().getContentAsString(), Map.class);
        return (String) body.get("accessToken");
    }

    private String assignBody(String adminLoginId, String scopeValue) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "adminLoginId", adminLoginId,
                "scopeType", "OFFICE",
                "scopeValue", scopeValue,
                "notes", "test assignment"));
    }
}
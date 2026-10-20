package com.votingapp.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.auth.entity.AdminAssignment;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.AdminScopeType;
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
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class AdminAssignmentControllerHasScopeTest {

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

    private UserAccount admin;
    private UserAccount superAdmin;
    private UUID assignedOfficeId;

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

        assignedOfficeId = UUID.randomUUID();
        assignments.saveAndFlush(new AdminAssignment(
                admin, AdminScopeType.OFFICE, assignedOfficeId.toString(),
                superAdmin, "test", Instant.now(clock)));
    }

    @Test
    void hasScopeRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/admin/assignments/" + admin.getId() + "/has-scope")
                        .param("scopeType", "OFFICE")
                        .param("scopeValue", assignedOfficeId.toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void hasScopeRequiresSuperAdmin() throws Exception {
        String adminToken = loginAs("admin1", "pw");

        mockMvc.perform(get("/admin/assignments/" + admin.getId() + "/has-scope")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("scopeType", "OFFICE")
                        .param("scopeValue", assignedOfficeId.toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void hasScopeReturnsTrueWhenAssigned() throws Exception {
        String superToken = loginAs("super1", "pw");

        mockMvc.perform(get("/admin/assignments/" + admin.getId() + "/has-scope")
                        .header("Authorization", "Bearer " + superToken)
                        .param("scopeType", "OFFICE")
                        .param("scopeValue", assignedOfficeId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasScope").value(true));
    }

    @Test
    void hasScopeReturnsFalseForDifferentOffice() throws Exception {
        String superToken = loginAs("super1", "pw");
        UUID differentOffice = UUID.randomUUID();

        mockMvc.perform(get("/admin/assignments/" + admin.getId() + "/has-scope")
                        .header("Authorization", "Bearer " + superToken)
                        .param("scopeType", "OFFICE")
                        .param("scopeValue", differentOffice.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasScope").value(false));
    }

    private String loginAs(String loginId, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "loginId", loginId,
                                "password", password,
                                "deviceId", "has-scope-test",
                                "forceLogout", true))))
                .andExpect(status().isOk())
                .andReturn();
        Map<?, ?> body = objectMapper.readValue(
                result.getResponse().getContentAsString(), Map.class);
        return (String) body.get("accessToken");
    }
}
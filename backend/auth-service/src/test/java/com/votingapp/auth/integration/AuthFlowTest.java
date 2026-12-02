package com.votingapp.auth.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.service.RateLimitService;
import com.votingapp.auth.service.impl.RateLimitServiceImpl;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowTest {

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
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired StringRedisTemplate redisTemplate;
    @Autowired RateLimitService rateLimitService;
    @Autowired Clock clock;

    private static final String DEVICE_1 = "device-alpha";
    private static final String DEVICE_2 = "device-beta";

    @BeforeEach
    void seed() {
        users.deleteAll();
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();

        // PR 3a: reset rate-limit buckets between test methods. Tests run in
        // the same JVM; without this, the LOGIN bucket (5/5min per loginId)
        // accumulates across methods and the 6th login test gets 429.
        if (rateLimitService instanceof RateLimitServiceImpl impl) {
            impl.clearAllBuckets();
        }

        users.saveAndFlush(new UserAccount(
                "voter1", passwordEncoder.encode("password"), UserRole.VOTER,
                UserAccount.AccountStatus.ACTIVE, null, Instant.now(clock)));
    }

    @Test
    void loginWithValidCredentialsReturnsTokens() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("voter1", "password", DEVICE_1, false)))
                .andExpect(status().isOk());
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("voter1", "wrong", DEVICE_1, false)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithUnknownUserReturns401() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("nobody", "any", DEVICE_1, false)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginWhileActiveSessionWithoutForceReturns409() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("voter1", "password", DEVICE_1, false)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("voter1", "password", DEVICE_2, false)))
                .andExpect(status().isConflict());
    }

    @Test
    void loginWithForceLogoutSucceeds() throws Exception {
        // VOTER and SUPER_ADMIN are single-device roles (forceLogout ignored), so use an ADMIN.
        users.saveAndFlush(new UserAccount(
                "admin1", passwordEncoder.encode("password"), UserRole.ADMIN,
                UserAccount.AccountStatus.ACTIVE, null, Instant.now(clock)));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("admin1", "password", DEVICE_1, false)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("admin1", "password", DEVICE_2, true)))
                .andExpect(status().isOk());
    }

    @Test
    void voterForceLogoutIsIgnoredAndReturns409() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("voter1", "password", DEVICE_1, false)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("voter1", "password", DEVICE_2, true)))
                .andExpect(status().isConflict());
    }

    @Test
    void refreshRotatesTokensAndInvalidatesOld() throws Exception {
        Map<String, Object> login = login();
        String sessionId = (String) login.get("sessionId");
        String refreshToken = (String) login.get("refreshToken");

        MvcResult rotateResult = mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sessionId", sessionId,
                                "refreshToken", refreshToken,
                                "deviceId", DEVICE_1))))
                .andExpect(status().isOk())
                .andReturn();
        Map<String, Object> rotated = objectMapper.readValue(
                rotateResult.getResponse().getContentAsString(), Map.class);
        String newRefresh = (String) rotated.get("refreshToken");
        org.junit.jupiter.api.Assertions.assertNotEquals(refreshToken, newRefresh);

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sessionId", sessionId,
                                "refreshToken", refreshToken,
                                "deviceId", DEVICE_1))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutInvalidatesSession() throws Exception {
        Map<String, Object> login = login();
        String sessionId = (String) login.get("sessionId");
        String refreshToken = (String) login.get("refreshToken");

        mockMvc.perform(post("/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sessionId", sessionId,
                                "refreshToken", refreshToken))))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sessionId", sessionId,
                                "refreshToken", refreshToken,
                                "deviceId", DEVICE_1))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void securedEndpointRejectsMissingToken() throws Exception {
        mockMvc.perform(get("/admin/assignments/" + java.util.UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void securedEndpointRejectsGarbageToken() throws Exception {
        mockMvc.perform(get("/admin/assignments/" + java.util.UUID.randomUUID())
                        .header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    private String loginBody(String loginId, String password, String deviceId, boolean force) {
        try {
            return objectMapper.writeValueAsString(Map.of(
                    "loginId", loginId,
                    "password", password,
                    "deviceId", deviceId,
                    "forceLogout", force));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Map<String, Object> login() throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("voter1", "password", DEVICE_1, false)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readValue(
                result.getResponse().getContentAsString(), Map.class);
    }
}
package com.votingapp.auth.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.OtpPurpose;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.service.OtpService;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(properties = {
        "app.otp.dev-log-otp=true",
        "app.recovery.cooling-off=PT0S"
})
@AutoConfigureMockMvc
class RecoveryFlowTest {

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
    @Autowired OtpService otpService;
    @Autowired StringRedisTemplate redisTemplate;
    @Autowired RateLimitService rateLimitService;
    @Autowired Clock clock;

    private UserAccount voter;

    @BeforeEach
    void seed() {
        users.deleteAll();
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
        // PR 3a/3b: reset rate-limit buckets between test methods. Tests run
        // in the same JVM; without this, the recovery-start rate limit
        // (5/hour per IP) accumulates across methods and causes spurious 404s.
        if (rateLimitService instanceof RateLimitServiceImpl impl) {
            impl.clearAllBuckets();
        }
        voter = users.saveAndFlush(new UserAccount(
                "voter@example.com",                       // loginId
                passwordEncoder.encode("pw"),
                UserRole.VOTER,
                UserAccount.AccountStatus.ACTIVE,
                null,                                      // appIdentityNumber
                "voter@example.com",                       // email ← required for recovery
                Instant.now(clock)));
    }

    // ─────────────────────────────────────────────────────────
    // PR 3b: anti-enumeration
    // ─────────────────────────────────────────────────────────

    @Test
    void startWithUnknownEmailReturns201ToPreventEnumeration() throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/recovery/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "nobody-" + UUID.randomUUID() + "@nowhere.example"))))
                .andExpect(status().isCreated())
                .andReturn();

        Map<?, ?> body = objectMapper.readValue(
                result.getResponse().getContentAsString(), Map.class);
        assertNotNull(body.get("recoveryId"),
                "unknown-email response must contain a recoveryId (anti-enumeration)");
    }

    // ─────────────────────────────────────────────────────────
    // Full happy path
    // ─────────────────────────────────────────────────────────

    @Test
    void fullFlowSucceeds() throws Exception {
        // 1. Start
        MvcResult start = mockMvc.perform(post("/auth/recovery/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "voter@example.com"))))
                .andExpect(status().isCreated())
                .andReturn();
        Map<?, ?> startBody = objectMapper.readValue(
                start.getResponse().getContentAsString(), Map.class);
        String recoveryId = (String) startBody.get("recoveryId");

        // 2. Get OTP (dev mode)
        String otp = otpService.issueOtp(voter.getId(), OtpPurpose.RECOVERY);

        // 3. Confirm OTP
        mockMvc.perform(post("/auth/recovery/confirm-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recoveryId", recoveryId,
                                "otp", otp))))
                .andExpect(status().isNoContent());

        // 4. Confirm biometric
        mockMvc.perform(post("/auth/recovery/confirm-biometric")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recoveryId", recoveryId,
                                "newDeviceId", "device-new"))))
                .andExpect(status().isNoContent());

        // 5. Complete (cooling-off is PT0S)
        // PR 3b: newPassword is required now.
        mockMvc.perform(post("/auth/recovery/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recoveryId", recoveryId,
                                "newPassword", "new-password-12345"))))
                .andExpect(status().isOk());
    }

    // ─────────────────────────────────────────────────────────
    // Stage enforcement
    // ─────────────────────────────────────────────────────────

    @Test
    void confirmOtpWrongStageReturns409() throws Exception {
        MvcResult start = mockMvc.perform(post("/auth/recovery/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "voter@example.com"))))
                .andExpect(status().isCreated())
                .andReturn();
        Map<?, ?> startBody = objectMapper.readValue(
                start.getResponse().getContentAsString(), Map.class);
        String recoveryId = (String) startBody.get("recoveryId");

        String otp = otpService.issueOtp(voter.getId(), OtpPurpose.RECOVERY);
        mockMvc.perform(post("/auth/recovery/confirm-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recoveryId", recoveryId,
                                "otp", otp))))
                .andExpect(status().isNoContent());

        // Second confirm → wrong stage (409)
        mockMvc.perform(post("/auth/recovery/confirm-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recoveryId", recoveryId,
                                "otp", otp))))
                .andExpect(status().isConflict());
    }
}
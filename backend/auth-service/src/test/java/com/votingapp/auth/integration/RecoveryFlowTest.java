package com.votingapp.auth.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.OtpPurpose;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.service.OtpService;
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
    @Autowired Clock clock;

    private UserAccount voter;

    @BeforeEach
    void seed() {
        users.deleteAll();
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
        voter = users.saveAndFlush(new UserAccount(
                "voter@example.com", passwordEncoder.encode("pw"), UserRole.VOTER,
                UserAccount.AccountStatus.ACTIVE, null, Instant.now(clock)));
    }

    @Test
    void startWithUnknownEmailReturns400() throws Exception {
        mockMvc.perform(post("/auth/recovery/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "nobody@example.com"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fullFlowSucceeds() throws Exception {
        // 1. Start
        MvcResult start = mockMvc.perform(post("/auth/recovery/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "voter@example.com"))))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> startBody = objectMapper.readValue(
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
        mockMvc.perform(post("/auth/recovery/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recoveryId", recoveryId))))
                .andExpect(status().isOk());
    }

    @Test
    void confirmOtpWrongStageReturns409() throws Exception {
        MvcResult start = mockMvc.perform(post("/auth/recovery/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "voter@example.com"))))
                .andReturn();
        Map<String, Object> startBody = objectMapper.readValue(
                start.getResponse().getContentAsString(), Map.class);
        String recoveryId = (String) startBody.get("recoveryId");

        String otp = otpService.issueOtp(voter.getId(), OtpPurpose.RECOVERY);
        mockMvc.perform(post("/auth/recovery/confirm-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recoveryId", recoveryId,
                                "otp", otp))))
                .andExpect(status().isNoContent());

        // Second confirm → wrong stage
        mockMvc.perform(post("/auth/recovery/confirm-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recoveryId", recoveryId,
                                "otp", otp))))
                .andExpect(status().isConflict());
    }
}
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
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(properties = "app.otp.dev-log-otp=true")
@AutoConfigureMockMvc
class OtpFlowTest {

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
                "voter1", passwordEncoder.encode("pw"), UserRole.VOTER,
                UserAccount.AccountStatus.ACTIVE, null, Instant.now(clock)));
    }

    @Test
    void verifyWithCorrectOtpReturns204() throws Exception {
        String otp = otpService.issueOtp(voter.getId(), OtpPurpose.LOGIN);

        mockMvc.perform(post("/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(voter.getId(), OtpPurpose.LOGIN, otp)))
                .andExpect(status().isNoContent());
    }

    @Test
    void verifyWithWrongOtpReturns400() throws Exception {
        String otp = otpService.issueOtp(voter.getId(), OtpPurpose.LOGIN);
        String wrong = otp.equals("000000") ? "111111" : "000000";

        mockMvc.perform(post("/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(voter.getId(), OtpPurpose.LOGIN, wrong)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void verifyWithoutIssueReturns400() throws Exception {
        UUID unknownUser = UUID.randomUUID();

        mockMvc.perform(post("/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(unknownUser, OtpPurpose.LOGIN, "123456")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void repeatedVerifyAfterSuccessReturns400() throws Exception {
        String otp = otpService.issueOtp(voter.getId(), OtpPurpose.LOGIN);

        mockMvc.perform(post("/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(voter.getId(), OtpPurpose.LOGIN, otp)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(voter.getId(), OtpPurpose.LOGIN, otp)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fiveWrongAttemptsReturn429() throws Exception {
        String otp = otpService.issueOtp(voter.getId(), OtpPurpose.LOGIN);
        String wrong = otp.equals("000000") ? "111111" : "000000";

        for (int i = 1; i <= 4; i++) {
            mockMvc.perform(post("/auth/otp/verify")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body(voter.getId(), OtpPurpose.LOGIN, wrong)))
                    .andExpect(status().isBadRequest());
        }

        mockMvc.perform(post("/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(voter.getId(), OtpPurpose.LOGIN, wrong)))
                .andExpect(status().isTooManyRequests());
    }

    private String body(UUID userId, OtpPurpose purpose, String code) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "userId", userId.toString(),
                "purpose", purpose.name(),
                "code", code));
    }
}
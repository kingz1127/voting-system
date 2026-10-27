package com.votingapp.auth.service;

import com.votingapp.auth.enums.OtpPurpose;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.service.impl.OtpServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration-style tests for OtpServiceImpl against a real Redis
 * container.
 *
 * PR 3a added a UserAccountRepository and RateLimitService to the
 * constructor. These tests mock both — the resendOtp() rate-limit path
 * is exercised separately in OtpResendTest.
 */
@Testcontainers
class OtpServiceImplTest {

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
                    .withExposedPorts(6379);

    private StringRedisTemplate template;
    private UserAccountRepository users;
    private RateLimitService rateLimit;
    private OtpServiceImpl service;
    private final SecureRandom random = new SecureRandom();

    @BeforeEach
    void setUp() {
        RedisStandaloneConfiguration cfg = new RedisStandaloneConfiguration(
                redis.getHost(), redis.getMappedPort(6379));
        LettuceConnectionFactory cf = new LettuceConnectionFactory(cfg);
        cf.afterPropertiesSet();
        template = new StringRedisTemplate(cf);
        template.afterPropertiesSet();
        template.getConnectionFactory().getConnection().serverCommands().flushAll();

        users = Mockito.mock(UserAccountRepository.class);
        rateLimit = Mockito.mock(RateLimitService.class);

        // devLogOtp=true so we can get the plaintext OTP for testing.
        service = new OtpServiceImpl(
                template, random, users, rateLimit,
                Duration.ofMinutes(5), true);
    }

    @Test
    void issuesAndVerifiesOtp() {
        UUID userId = UUID.randomUUID();
        String otp = service.issueOtp(userId, OtpPurpose.LOGIN);
        assertNotNull(otp);
        assertEquals(6, otp.length());

        assertDoesNotThrow(() -> service.verifyOtp(userId, OtpPurpose.LOGIN, otp));
    }

    @Test
    void issuingTwiceReplacesOtp() {
        UUID userId = UUID.randomUUID();
        String first = service.issueOtp(userId, OtpPurpose.LOGIN);
        String second = service.issueOtp(userId, OtpPurpose.LOGIN);

        assertThrows(OtpService.OtpInvalidException.class,
                () -> service.verifyOtp(userId, OtpPurpose.LOGIN, first));
        assertDoesNotThrow(() -> service.verifyOtp(userId, OtpPurpose.LOGIN, second));
    }

    @Test
    void wrongCodeThrowsInvalid() {
        UUID userId = UUID.randomUUID();
        String otp = service.issueOtp(userId, OtpPurpose.LOGIN);
        String wrong = otp.equals("000000") ? "111111" : "000000";

        assertThrows(OtpService.OtpInvalidException.class,
                () -> service.verifyOtp(userId, OtpPurpose.LOGIN, wrong));
    }

    @Test
    void fiveWrongAttemptsExceedLimit() {
        UUID userId = UUID.randomUUID();
        String otp = service.issueOtp(userId, OtpPurpose.LOGIN);
        String wrong = otp.equals("000000") ? "111111" : "000000";

        for (int i = 1; i <= 4; i++) {
            assertThrows(OtpService.OtpInvalidException.class,
                    () -> service.verifyOtp(userId, OtpPurpose.LOGIN, wrong));
        }

        assertThrows(OtpService.OtpAttemptsExceededException.class,
                () -> service.verifyOtp(userId, OtpPurpose.LOGIN, wrong));

        assertThrows(OtpService.OtpExpiredException.class,
                () -> service.verifyOtp(userId, OtpPurpose.LOGIN, otp));
    }

    @Test
    void verificationIsSingleUse() {
        UUID userId = UUID.randomUUID();
        String otp = service.issueOtp(userId, OtpPurpose.LOGIN);
        assertDoesNotThrow(() -> service.verifyOtp(userId, OtpPurpose.LOGIN, otp));
        assertThrows(OtpService.OtpExpiredException.class,
                () -> service.verifyOtp(userId, OtpPurpose.LOGIN, otp));
    }

    @Test
    void verifyWithoutIssueThrowsExpired() {
        UUID userId = UUID.randomUUID();
        assertThrows(OtpService.OtpExpiredException.class,
                () -> service.verifyOtp(userId, OtpPurpose.LOGIN, "123456"));
    }

    @Test
    void clearOtpRemoves() {
        UUID userId = UUID.randomUUID();
        String otp = service.issueOtp(userId, OtpPurpose.LOGIN);
        service.clearOtp(userId, OtpPurpose.LOGIN);
        assertThrows(OtpService.OtpExpiredException.class,
                () -> service.verifyOtp(userId, OtpPurpose.LOGIN, otp));
    }

    @Test
    void otpIsHashedInRedis() {
        UUID userId = UUID.randomUUID();
        String otp = service.issueOtp(userId, OtpPurpose.LOGIN);
        String stored = template.opsForValue().get("auth:otp:" + userId + ":LOGIN");
        assertNotNull(stored);
        assertTrue(!stored.equals(otp), "OTP must be stored hashed, not plaintext");
        assertEquals(64, stored.length(), "SHA-256 hex should be 64 characters");
    }

    @Test
    void nonDevModeReturnsNullPlaintext() {
        OtpServiceImpl prodSvc = new OtpServiceImpl(
                template, random, users, rateLimit,
                Duration.ofMinutes(5), false);
        UUID userId = UUID.randomUUID();
        assertNull(prodSvc.issueOtp(userId, OtpPurpose.LOGIN));
    }

    private static void assertNull(Object o) {
        org.junit.jupiter.api.Assertions.assertNull(o);
    }
}
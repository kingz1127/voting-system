package com.votingapp.auth.service;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.OtpPurpose;
import com.votingapp.auth.enums.RecoveryStage;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.service.impl.RecoveryServiceImpl;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Testcontainers
class RecoveryServiceImplTest {

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
                    .withExposedPorts(6379);

    private static final String IP_HASH = "test-ip-hash";
    private static final String CORRELATION_ID = "test-correlation";
    private static final String NEW_PASSWORD = "new-password-12345";

    private StringRedisTemplate template;
    private OtpService otpService;
    private UserAccountRepository users;
    private DeviceSessionService sessionService;
    private PasswordEncoder passwordEncoder;
    private RateLimitService rateLimit;
    private KafkaTemplate<String, Object> kafka;
    private RecoveryServiceImpl service;
    private final Clock clock =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        RedisStandaloneConfiguration cfg = new RedisStandaloneConfiguration(
                redis.getHost(), redis.getMappedPort(6379));
        LettuceConnectionFactory cf = new LettuceConnectionFactory(cfg);
        cf.afterPropertiesSet();
        template = new StringRedisTemplate(cf);
        template.afterPropertiesSet();
        template.getConnectionFactory().getConnection().serverCommands().flushAll();

        otpService = Mockito.mock(OtpService.class);
        users = Mockito.mock(UserAccountRepository.class);
        sessionService = Mockito.mock(DeviceSessionService.class);
        passwordEncoder = Mockito.mock(PasswordEncoder.class);
        rateLimit = Mockito.mock(RateLimitService.class);
        kafka = mock(KafkaTemplate.class);

        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-pw");
        when(otpService.issueOtpForNotification(any(), any())).thenReturn("123456");

        CompletableFuture<SendResult<String, Object>> future =
                CompletableFuture.completedFuture(null);
        when(kafka.send(anyString(), anyString(), any())).thenReturn(future);

        service = new RecoveryServiceImpl(
                template, otpService, users, sessionService,
                passwordEncoder, rateLimit, kafka,
                clock, Duration.ofDays(1), Duration.ofHours(24), Duration.ofMinutes(5));
    }

    private UserAccount persistUser(String email) {
        UserAccount u = new UserAccount(
                email, "hash", UserRole.VOTER,
                UserAccount.AccountStatus.ACTIVE, null,
                email,
                true,
                Instant.now(clock));
        try {
            Field f = UserAccount.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(u, UUID.randomUUID());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("reflection", e);
        }
        return u;
    }

    @Test
    void startRecoveryForUnknownEmailReturnsUuidWithoutThrowing() {
        when(users.findByEmail("unknown@x.com")).thenReturn(Optional.empty());
        UUID id = service.startRecovery("unknown@x.com", IP_HASH, CORRELATION_ID);
        assertTrue(service.findRecovery(id).isEmpty());
        verify(otpService, never()).issueOtpForNotification(any(), any());
    }

    @Test
    void startRecoveryIssuesOtpAndRecordsStage() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByEmail("v@x.com")).thenReturn(Optional.of(u));

        UUID id = service.startRecovery("v@x.com", IP_HASH, CORRELATION_ID);

        verify(otpService).issueOtpForNotification(u.getId(), OtpPurpose.RECOVERY);
        verify(kafka, atLeast(2)).send(anyString(), anyString(), any());

        RecoveryService.RecoveryInfo info = service.findRecovery(id).orElseThrow();
        assertEquals(RecoveryStage.REQUESTED, info.stage());
        assertEquals("v@x.com", info.userEmail());
    }

    @Test
    void confirmOtpAdvancesStage() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByEmail("v@x.com")).thenReturn(Optional.of(u));
        UUID id = service.startRecovery("v@x.com", IP_HASH, CORRELATION_ID);

        service.confirmOtp(id, "123456");
        verify(otpService).verifyOtp(u.getId(), OtpPurpose.RECOVERY, "123456");

        assertEquals(RecoveryStage.OTP_VERIFIED,
                service.findRecovery(id).orElseThrow().stage());
    }

    @Test
    void confirmOtpRejectsWrongStage() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByEmail("v@x.com")).thenReturn(Optional.of(u));
        UUID id = service.startRecovery("v@x.com", IP_HASH, CORRELATION_ID);
        service.confirmOtp(id, "123456");

        assertThrows(RecoveryService.RecoveryStageException.class,
                () -> service.confirmOtp(id, "123456"));
    }

    @Test
    void confirmBiometricStartsCoolingOff() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByEmail("v@x.com")).thenReturn(Optional.of(u));
        UUID id = service.startRecovery("v@x.com", IP_HASH, CORRELATION_ID);
        service.confirmOtp(id, "123456");

        service.confirmBiometric(id, "device-NEW");

        RecoveryService.RecoveryInfo info = service.findRecovery(id).orElseThrow();
        assertEquals(RecoveryStage.COOLING_OFF, info.stage());
        assertEquals(Instant.now(clock).plus(Duration.ofHours(24)),
                info.coolingOffEndsAt());
    }

    @Test
    void completeRecoveryRejectsBeforeCoolingOffElapsed() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByEmail("v@x.com")).thenReturn(Optional.of(u));
        UUID id = service.startRecovery("v@x.com", IP_HASH, CORRELATION_ID);
        service.confirmOtp(id, "123456");
        service.confirmBiometric(id, "device-NEW");

        assertThrows(RecoveryService.CoolingOffNotElapsedException.class,
                () -> service.completeRecovery(id, NEW_PASSWORD));
    }

    @Test
    void completeRecoveryWorksAfterCoolingOff() {
        RecoveryServiceImpl zeroCoolingSvc = new RecoveryServiceImpl(
                template, otpService, users, sessionService,
                passwordEncoder, rateLimit, kafka,
                clock, Duration.ofDays(1), Duration.ZERO, Duration.ofMinutes(5));

        UserAccount u = persistUser("v@x.com");
        when(users.findByEmail("v@x.com")).thenReturn(Optional.of(u));
        when(users.findById(u.getId())).thenReturn(Optional.of(u));

        UUID id = zeroCoolingSvc.startRecovery("v@x.com", IP_HASH, CORRELATION_ID);
        zeroCoolingSvc.confirmOtp(id, "123456");
        zeroCoolingSvc.confirmBiometric(id, "device-NEW");

        RecoveryService.RecoveryCompletion result =
                zeroCoolingSvc.completeRecovery(id, NEW_PASSWORD);
        assertEquals(u.getId(), result.userId());
        assertEquals("v@x.com", result.userEmail());
        assertEquals("device-NEW", result.newDeviceId());

        verify(passwordEncoder).encode(NEW_PASSWORD);
        verify(users).save(u);
        verify(sessionService).deleteAllSessionsForUser(u.getId());

        assertTrue(zeroCoolingSvc.findRecovery(id).isEmpty());
    }

    @Test
    void cancelRecoveryClearsEverything() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByEmail("v@x.com")).thenReturn(Optional.of(u));
        UUID id = service.startRecovery("v@x.com", IP_HASH, CORRELATION_ID);
        service.cancelRecovery(id);

        assertTrue(service.findRecovery(id).isEmpty());
        verify(otpService).clearOtp(u.getId(), OtpPurpose.RECOVERY);
    }

    @Test
    void findRecoveryReturnsEmptyForUnknownId() {
        assertTrue(service.findRecovery(UUID.randomUUID()).isEmpty());
    }
}
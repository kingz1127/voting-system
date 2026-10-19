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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Testcontainers
class RecoveryServiceImplTest {

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
                    .withExposedPorts(6379);

    private StringRedisTemplate template;
    private OtpService otpService;
    private UserAccountRepository users;
    private RecoveryServiceImpl service;
    private final Clock clock =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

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
        service = new RecoveryServiceImpl(
                template, otpService, users, clock,
                Duration.ofDays(1), Duration.ofHours(24));
    }

    private UserAccount persistUser(String email) {
        UserAccount u = new UserAccount(
                email, "hash", UserRole.VOTER,
                UserAccount.AccountStatus.ACTIVE, null, Instant.now(clock));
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
    void startRecoveryRejectsUnknownEmail() {
        when(users.findByLoginId("unknown@x.com")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> service.startRecovery("unknown@x.com"));
    }

    @Test
    void startRecoveryIssuesOtpAndRecordsStage() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByLoginId("v@x.com")).thenReturn(Optional.of(u));

        UUID id = service.startRecovery("v@x.com");

        verify(otpService).issueOtp(u.getId(), OtpPurpose.RECOVERY);
        RecoveryService.RecoveryInfo info = service.findRecovery(id).orElseThrow();
        assertEquals(RecoveryStage.REQUESTED, info.stage());
        assertEquals("v@x.com", info.userEmail());
    }

    @Test
    void confirmOtpAdvancesStage() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByLoginId("v@x.com")).thenReturn(Optional.of(u));
        UUID id = service.startRecovery("v@x.com");

        service.confirmOtp(id, "123456");
        verify(otpService).verifyOtp(u.getId(), OtpPurpose.RECOVERY, "123456");

        assertEquals(RecoveryStage.OTP_VERIFIED,
                service.findRecovery(id).orElseThrow().stage());
    }

    @Test
    void confirmOtpRejectsWrongStage() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByLoginId("v@x.com")).thenReturn(Optional.of(u));
        UUID id = service.startRecovery("v@x.com");
        service.confirmOtp(id, "123456");

        assertThrows(RecoveryService.RecoveryStageException.class,
                () -> service.confirmOtp(id, "123456"));
    }

    @Test
    void confirmBiometricStartsCoolingOff() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByLoginId("v@x.com")).thenReturn(Optional.of(u));
        UUID id = service.startRecovery("v@x.com");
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
        when(users.findByLoginId("v@x.com")).thenReturn(Optional.of(u));
        UUID id = service.startRecovery("v@x.com");
        service.confirmOtp(id, "123456");
        service.confirmBiometric(id, "device-NEW");

        // Clock has not moved — cooling-off just started, so completeRecovery
        // must reject.
        assertThrows(RecoveryService.CoolingOffNotElapsedException.class,
                () -> service.completeRecovery(id));
    }

    @Test
    void completeRecoveryWorksAfterCoolingOff() {
        // For this test, we do not use the fixed clock; instead we use a
        // service whose cooling-off is zero, to simulate "time has passed".
        RecoveryServiceImpl zeroCoolingSvc = new RecoveryServiceImpl(
                template, otpService, users, clock,
                Duration.ofDays(1), Duration.ZERO);

        UserAccount u = persistUser("v@x.com");
        when(users.findByLoginId("v@x.com")).thenReturn(Optional.of(u));
        UUID id = zeroCoolingSvc.startRecovery("v@x.com");
        zeroCoolingSvc.confirmOtp(id, "123456");
        zeroCoolingSvc.confirmBiometric(id, "device-NEW");

        RecoveryService.RecoveryCompletion result = zeroCoolingSvc.completeRecovery(id);
        assertEquals(u.getId(), result.userId());
        assertEquals("v@x.com", result.userEmail());
        assertEquals("device-NEW", result.newDeviceId());

        // After completion the record is deleted.
        assertTrue(zeroCoolingSvc.findRecovery(id).isEmpty());
    }

    @Test
    void cancelRecoveryClearsEverything() {
        UserAccount u = persistUser("v@x.com");
        when(users.findByLoginId("v@x.com")).thenReturn(Optional.of(u));
        UUID id = service.startRecovery("v@x.com");
        service.cancelRecovery(id);

        assertTrue(service.findRecovery(id).isEmpty());
        verify(otpService).clearOtp(u.getId(), OtpPurpose.RECOVERY);
    }

    @Test
    void findRecoveryReturnsEmptyForUnknownId() {
        assertTrue(service.findRecovery(UUID.randomUUID()).isEmpty());
    }
}
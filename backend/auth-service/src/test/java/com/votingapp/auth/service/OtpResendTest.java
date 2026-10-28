package com.votingapp.auth.service;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.OtpPurpose;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.security.RateLimitBuckets;
import com.votingapp.auth.service.impl.OtpServiceImpl;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.security.SecureRandom;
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

class OtpResendTest {

    private static final Duration OTP_TTL = Duration.ofMinutes(5);
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-10-27T00:00:00Z"), ZoneOffset.UTC);

    private StringRedisTemplate redis;
    private ValueOperations<String, String> valueOps;
    private UserAccountRepository users;
    private RateLimitService rateLimit;
    private KafkaTemplate<String, Object> kafka;
    private OtpServiceImpl service;

    private UUID userId;
    private UserAccount activeUser;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);

        users = mock(UserAccountRepository.class);
        rateLimit = mock(RateLimitService.class);
        kafka = mock(KafkaTemplate.class);

        // KafkaTemplate.send returns CompletableFuture<SendResult>, not null.
        CompletableFuture<SendResult<String, Object>> future =
                CompletableFuture.completedFuture(null);
        when(kafka.send(anyString(), anyString(), any())).thenReturn(future);

        userId = UUID.randomUUID();
        activeUser = new UserAccount(
                "voter-" + userId,
                "bcrypt-hash",
                UserRole.VOTER,
                UserAccount.AccountStatus.ACTIVE,
                "AIN-TEST",
                "voter-" + userId + "@example.com",
                true,
                Instant.now(CLOCK));

        service = new OtpServiceImpl(
                redis, new SecureRandom(), users, rateLimit, kafka, CLOCK, OTP_TTL, false);
    }

    @Test
    void resendForActiveUserReturnsNullInProdMode() {
        when(users.findById(userId)).thenReturn(Optional.of(activeUser));
        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        String result = service.resendOtp(userId, OtpPurpose.REGISTRATION);
        assertNull(result);
        verify(valueOps).set(eq("auth:otp:" + userId + ":REGISTRATION"),
                anyString(), eq(OTP_TTL));
        verify(kafka).send(anyString(), anyString(), any());
    }

    @Test
    void resendForUnknownUserReturnsNullWithoutIssuingOtp() {
        UUID unknown = UUID.randomUUID();
        when(users.findById(unknown)).thenReturn(Optional.empty());
        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        String result = service.resendOtp(unknown, OtpPurpose.REGISTRATION);
        assertNull(result);
        verify(valueOps, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void resendForInactiveUserReturnsNullWithoutIssuingOtp() {
        UserAccount suspended = new UserAccount(
                "voter-suspended", "bcrypt-hash", UserRole.VOTER,
                UserAccount.AccountStatus.SUSPENDED, null, null,
                true, Instant.now(CLOCK));
        when(users.findById(userId)).thenReturn(Optional.of(suspended));
        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        String result = service.resendOtp(userId, OtpPurpose.REGISTRATION);
        assertNull(result);
        verify(valueOps, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void rateLimitCheckedBeforeUserLookup() {
        UUID unknown = UUID.randomUUID();
        when(users.findById(unknown)).thenReturn(Optional.empty());

        doThrow(new RateLimitService.RateLimitExceededException(Duration.ofMinutes(5)))
                .when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        assertThrows(RateLimitService.RateLimitExceededException.class,
                () -> service.resendOtp(unknown, OtpPurpose.REGISTRATION));

        verify(users, never()).findById(any());
    }

    @Test
    void rateLimitBucketKeyIncludesPurpose() {
        when(users.findById(userId)).thenReturn(Optional.of(activeUser));
        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        service.resendOtp(userId, OtpPurpose.REGISTRATION);
        service.resendOtp(userId, OtpPurpose.LOGIN);

        verify(rateLimit).tryAcquireOrThrow(
                eq(RateLimitBuckets.OTP_RESEND.key(userId + ":REGISTRATION")),
                eq(RateLimitBuckets.OTP_RESEND.capacity()),
                eq(RateLimitBuckets.OTP_RESEND.refill()));
        verify(rateLimit).tryAcquireOrThrow(
                eq(RateLimitBuckets.OTP_RESEND.key(userId + ":LOGIN")),
                eq(RateLimitBuckets.OTP_RESEND.capacity()),
                eq(RateLimitBuckets.OTP_RESEND.refill()));
    }

    @Test
    void resendOverwritesExistingOtp() {
        when(users.findById(userId)).thenReturn(Optional.of(activeUser));
        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        service.resendOtp(userId, OtpPurpose.REGISTRATION);
        service.resendOtp(userId, OtpPurpose.REGISTRATION);

        verify(valueOps, times(2)).set(
                eq("auth:otp:" + userId + ":REGISTRATION"), anyString(), eq(OTP_TTL));
        verify(redis, times(2)).delete("auth:otp-attempts:" + userId + ":REGISTRATION");
    }

    @Test
    void rejectsNullUserId() {
        assertThrows(IllegalArgumentException.class,
                () -> service.resendOtp(null, OtpPurpose.REGISTRATION));
    }

    @Test
    void rejectsNullPurpose() {
        assertThrows(IllegalArgumentException.class,
                () -> service.resendOtp(userId, null));
    }
}
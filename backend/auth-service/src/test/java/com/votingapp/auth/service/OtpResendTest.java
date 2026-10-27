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

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Verifies the resend endpoint's anti-enumeration and rate-limiting semantics.
 *
 * <p>Uses Mockito for Redis and the repository. The Redis operations used by
 * OtpServiceImpl are simple (set, get, delete, increment, expire) and easy to
 * simulate with a mocked ValueOperations.
 */
class OtpResendTest {

    private static final Duration OTP_TTL = Duration.ofMinutes(5);

    private StringRedisTemplate redis;
    private ValueOperations<String, String> valueOps;
    private UserAccountRepository users;
    private RateLimitService rateLimit;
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

        userId = UUID.randomUUID();
        activeUser = new UserAccount(
                "voter-" + userId,
                "bcrypt-hash",
                UserRole.VOTER,
                UserAccount.AccountStatus.ACTIVE,
                "AIN-TEST",
                Instant.now());

        service = new OtpServiceImpl(
                redis,
                new SecureRandom(),
                users,
                rateLimit,
                OTP_TTL,
                /* devLogOtp */ false);
    }

    // ─────────────────────────────────────────────────────────
    // Resend succeeds for active user
    // ─────────────────────────────────────────────────────────

    @Test
    void resendForActiveUserReturnsNewOtp() {
        when(users.findById(userId)).thenReturn(Optional.of(activeUser));
        // Rate limit allows the call
        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        // resendOtp calls issueOtp internally when devLogOtp=false returns null
        // — but the OTP is still stored in Redis. We verify the Redis SET was called.
        String result = service.resendOtp(userId, OtpPurpose.REGISTRATION);

        // devLogOtp=false means the plaintext is not returned to the caller.
        // The response body itself only says "accepted".
        assertNull(result);

        // Redis SET must have been called with an OTP hash for this (user, purpose)
        verify(valueOps).set(
                eq("auth:otp:" + userId + ":REGISTRATION"),
                anyString(),
                eq(OTP_TTL));
    }

    // ─────────────────────────────────────────────────────────
    // Anti-enumeration: unknown userId → same response, no OTP issued
    // ─────────────────────────────────────────────────────────

    @Test
    void resendForUnknownUserReturnsSilentlyWithoutOtp() {
        UUID unknown = UUID.randomUUID();
        when(users.findById(unknown)).thenReturn(Optional.empty());
        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        String result = service.resendOtp(unknown, OtpPurpose.REGISTRATION);

        assertNull(result);
        // No OTP issued
        verify(valueOps, never()).set(anyString(), anyString(), any(Duration.class));
    }

    // ─────────────────────────────────────────────────────────
    // Anti-enumeration: inactive user → same response, no OTP issued
    // ─────────────────────────────────────────────────────────

    @Test
    void resendForInactiveUserReturnsSilentlyWithoutOtp() {
        UserAccount suspended = new UserAccount(
                "voter-suspended",
                "bcrypt-hash",
                UserRole.VOTER,
                UserAccount.AccountStatus.SUSPENDED,
                null,
                Instant.now());
        when(users.findById(userId)).thenReturn(Optional.of(suspended));
        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        String result = service.resendOtp(userId, OtpPurpose.REGISTRATION);

        assertNull(result);
        verify(valueOps, never()).set(anyString(), anyString(), any(Duration.class));
    }

    // ─────────────────────────────────────────────────────────
    // Rate limit is checked BEFORE existence — same exception for known and unknown
    // ─────────────────────────────────────────────────────────

    @Test
    void rateLimitCheckedBeforeUserLookup() {
        UUID unknown = UUID.randomUUID();
        // User does not exist
        when(users.findById(unknown)).thenReturn(Optional.empty());

        // Rate limit rejects
        doThrow(new RateLimitService.RateLimitExceededException(Duration.ofMinutes(5)))
                .when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        // Same exception thrown regardless of user existence
        assertThrows(RateLimitService.RateLimitExceededException.class,
                () -> service.resendOtp(unknown, OtpPurpose.REGISTRATION));

        // User lookup must NOT have happened (rate limit ran first)
        verify(users, never()).findById(any());
    }

    // ─────────────────────────────────────────────────────────
    // Rate limit bucket is per (userId, purpose)
    // ─────────────────────────────────────────────────────────

    @Test
    void rateLimitBucketKeyIncludesPurpose() {
        when(users.findById(userId)).thenReturn(Optional.of(activeUser));
        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        service.resendOtp(userId, OtpPurpose.REGISTRATION);
        service.resendOtp(userId, OtpPurpose.LOGIN);

        // Two different bucket keys should have been used
        verify(rateLimit).tryAcquireOrThrow(
                eq(RateLimitBuckets.OTP_RESEND.key(userId + ":REGISTRATION")),
                eq(RateLimitBuckets.OTP_RESEND.capacity()),
                eq(RateLimitBuckets.OTP_RESEND.refill()));
        verify(rateLimit).tryAcquireOrThrow(
                eq(RateLimitBuckets.OTP_RESEND.key(userId + ":LOGIN")),
                eq(RateLimitBuckets.OTP_RESEND.capacity()),
                eq(RateLimitBuckets.OTP_RESEND.refill()));
    }

    // ─────────────────────────────────────────────────────────
    // Resend invalidates the previous OTP
    // ─────────────────────────────────────────────────────────

    @Test
    void resendOverwritesExistingOtp() {
        when(users.findById(userId)).thenReturn(Optional.of(activeUser));
        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());

        // First issue
        service.resendOtp(userId, OtpPurpose.REGISTRATION);
        // Second issue — should overwrite with a new value at the same key
        service.resendOtp(userId, OtpPurpose.REGISTRATION);

        // Redis SET on the same key twice. The second call replaces the first.
        verify(valueOps, times(2)).set(
                eq("auth:otp:" + userId + ":REGISTRATION"),
                anyString(),
                eq(OTP_TTL));
        // The attempts counter is deleted on each issue (reset)
        verify(redis, times(2)).delete("auth:otp-attempts:" + userId + ":REGISTRATION");
    }

    // ─────────────────────────────────────────────────────────
    // Null checks
    // ─────────────────────────────────────────────────────────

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
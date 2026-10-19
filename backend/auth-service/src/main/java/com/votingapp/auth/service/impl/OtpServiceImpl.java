package com.votingapp.auth.service.impl;

import com.votingapp.auth.enums.OtpPurpose;
import com.votingapp.auth.service.OtpService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.UUID;

@Service
public class OtpServiceImpl implements OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpServiceImpl.class);

    private static final String OTP_PREFIX = "auth:otp:";
    private static final String ATTEMPTS_PREFIX = "auth:otp-attempts:";
    private static final int OTP_DIGITS = 6;
    private static final int MAX_ATTEMPTS = 5;

    private final StringRedisTemplate redis;
    private final SecureRandom secureRandom;
    private final Duration otpTtl;
    private final boolean devLogOtp;

    public OtpServiceImpl(StringRedisTemplate redis,
                          SecureRandom secureRandom,
                          @Value("${app.otp.ttl:PT5M}") Duration otpTtl,
                          @Value("${app.otp.dev-log-otp:false}") boolean devLogOtp) {
        if (otpTtl.isNegative() || otpTtl.isZero()) {
            throw new IllegalArgumentException("app.otp.ttl must be positive");
        }
        this.redis = redis;
        this.secureRandom = secureRandom;
        this.otpTtl = otpTtl;
        this.devLogOtp = devLogOtp;
    }

    @Override
    public String issueOtp(UUID userId, OtpPurpose purpose) {
        requireNonNull(userId, "userId");
        requireNonNull(purpose, "purpose");

        String code = generateCode();
        String otpKey = otpKey(userId, purpose);
        String attemptsKey = attemptsKey(userId, purpose);

        redis.opsForValue().set(otpKey, sha256Hex(code), otpTtl);
        redis.delete(attemptsKey); // reset attempts for a fresh code

        if (devLogOtp) {
            log.warn("");
            log.warn("*** DEV OTP for user={} purpose={}: {} ***", userId, purpose, code);
            log.warn("    Valid for {}. Do not enable dev-log-otp in production.", otpTtl);
            log.warn("");
        } else {
            log.info("OTP issued: userId={} purpose={} (plaintext not logged)", userId, purpose);
        }

        // Return plaintext ONLY in dev mode. Otherwise the caller will get a
        // notification-dispatched OTP via the notification service (Batch 8).
        return devLogOtp ? code : null;
    }

    @Override
    public void verifyOtp(UUID userId, OtpPurpose purpose, String submittedCode) {
        requireNonNull(userId, "userId");
        requireNonNull(purpose, "purpose");
        if (submittedCode == null || submittedCode.isBlank()) {
            throw new OtpInvalidException("OTP is required");
        }

        String otpKey = otpKey(userId, purpose);
        String attemptsKey = attemptsKey(userId, purpose);

        String storedHash = redis.opsForValue().get(otpKey);
        if (storedHash == null) {
            throw new OtpExpiredException("OTP expired or never issued");
        }

        String submittedHash = sha256Hex(submittedCode.trim());
        boolean matches = MessageDigest.isEqual(
                storedHash.getBytes(StandardCharsets.UTF_8),
                submittedHash.getBytes(StandardCharsets.UTF_8));

        if (matches) {
            redis.delete(otpKey);
            redis.delete(attemptsKey);
            log.info("OTP verified: userId={} purpose={}", userId, purpose);
            return;
        }

        // Increment attempts and check limit.
        Long attempts = redis.opsForValue().increment(attemptsKey);
        if (attempts != null && attempts == 1L) {
            redis.expire(attemptsKey, otpTtl);
        }
        if (attempts != null && attempts >= MAX_ATTEMPTS) {
            redis.delete(otpKey);
            redis.delete(attemptsKey);
            log.warn("OTP attempts exceeded: userId={} purpose={}", userId, purpose);
            throw new OtpAttemptsExceededException("Too many incorrect attempts");
        }

        throw new OtpInvalidException("OTP is incorrect");
    }

    @Override
    public void clearOtp(UUID userId, OtpPurpose purpose) {
        requireNonNull(userId, "userId");
        requireNonNull(purpose, "purpose");
        redis.delete(otpKey(userId, purpose));
        redis.delete(attemptsKey(userId, purpose));
    }

    private String generateCode() {
        int max = (int) Math.pow(10, OTP_DIGITS);
        int n = secureRandom.nextInt(max);
        return String.format("%0" + OTP_DIGITS + "d", n);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static String otpKey(UUID userId, OtpPurpose purpose) {
        return OTP_PREFIX + userId + ":" + purpose;
    }

    private static String attemptsKey(UUID userId, OtpPurpose purpose) {
        return ATTEMPTS_PREFIX + userId + ":" + purpose;
    }

    private static void requireNonNull(Object v, String name) {
        if (v == null) {
            throw new IllegalArgumentException(name + " is required");
        }
    }
}
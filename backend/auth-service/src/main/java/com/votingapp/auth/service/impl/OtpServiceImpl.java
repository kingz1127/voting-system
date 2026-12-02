//package com.votingapp.auth.service.impl;
//
//import com.votingapp.auth.entity.UserAccount;
//import com.votingapp.auth.enums.OtpPurpose;
//import com.votingapp.auth.repository.UserAccountRepository;
//import com.votingapp.auth.security.RateLimitBuckets;
//import com.votingapp.auth.service.OtpService;
//import com.votingapp.auth.service.RateLimitService;
//import com.votingapp.common.constants.KafkaTopics;
//import com.votingapp.common.events.NotificationRequestedEvent;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.data.redis.core.StringRedisTemplate;
//import org.springframework.kafka.core.KafkaTemplate;
//import org.springframework.stereotype.Service;
//
//import java.nio.charset.StandardCharsets;
//import java.security.MessageDigest;
//import java.security.NoSuchAlgorithmException;
//import java.security.SecureRandom;
//import java.time.Clock;
//import java.time.Duration;
//import java.time.Instant;
//import java.util.Map;
//import java.util.UUID;
//
//@Service
//public class OtpServiceImpl implements OtpService {
//
//    private static final Logger log = LoggerFactory.getLogger(OtpServiceImpl.class);
//
//    private static final String OTP_PREFIX = "auth:otp:";
//    private static final String ATTEMPTS_PREFIX = "auth:otp-attempts:";
//    private static final int OTP_DIGITS = 6;
//    private static final int MAX_ATTEMPTS = 5;
//
//    private final StringRedisTemplate redis;
//    private final SecureRandom secureRandom;
//    private final UserAccountRepository users;
//    private final RateLimitService rateLimit;
//    private final KafkaTemplate<String, Object> kafka;
//    private final Clock clock;
//    private final Duration otpTtl;
//    private final boolean devLogOtp;
//
//    public OtpServiceImpl(StringRedisTemplate redis,
//                          SecureRandom secureRandom,
//                          UserAccountRepository users,
//                          RateLimitService rateLimit,
//                          KafkaTemplate<String, Object> kafka,
//                          Clock clock,
//                          @Value("${app.otp.ttl:PT5M}") Duration otpTtl,
//                          @Value("${app.otp.dev-log-otp:false}") boolean devLogOtp) {
//        if (otpTtl.isNegative() || otpTtl.isZero()) {
//            throw new IllegalArgumentException("app.otp.ttl must be positive");
//        }
//        this.redis = redis;
//        this.secureRandom = secureRandom;
//        this.users = users;
//        this.rateLimit = rateLimit;
//        this.kafka = kafka;
//        this.clock = clock;
//        this.otpTtl = otpTtl;
//        this.devLogOtp = devLogOtp;
//    }
//
//    @Override
//    public String issueOtp(UUID userId, OtpPurpose purpose) {
//        requireNonNull(userId, "userId");
//        requireNonNull(purpose, "purpose");
//
//        String code = issueOtpInternal(userId, purpose, devLogOtp);
//
//        // Preserve legacy contract: only return plaintext in dev-log-otp mode.
//        // Callers that need the plaintext for notification must use
//        // issueOtpForNotification instead.
//        return devLogOtp ? code : null;
//    }
//
//    @Override
//    public String issueOtpForNotification(UUID userId, OtpPurpose purpose) {
//        requireNonNull(userId, "userId");
//        requireNonNull(purpose, "purpose");
//        return issueOtpInternal(userId, purpose, /* logInDev */ false);
//    }
//
//    private String issueOtpInternal(UUID userId, OtpPurpose purpose, boolean logInDev) {
//        String code = generateCode();
//        String otpKey = otpKey(userId, purpose);
//        String attemptsKey = attemptsKey(userId, purpose);
//
//        redis.opsForValue().set(otpKey, sha256Hex(code), otpTtl);
//        redis.delete(attemptsKey);
//
//        if (logInDev) {
//            log.warn("");
//            log.warn("*** DEV OTP for user={} purpose={}: {} ***", userId, purpose, code);
//            log.warn("    Valid for {}. Do not enable dev-log-otp in production.", otpTtl);
//            log.warn("");
//        } else {
//            log.info("OTP issued: userId={} purpose={} (plaintext not logged)", userId, purpose);
//        }
//
//        return code;
//    }
//
//    @Override
//    public String resendOtp(UUID userId, OtpPurpose purpose) {
//        requireNonNull(userId, "userId");
//        requireNonNull(purpose, "purpose");
//
//        // Rate limit BEFORE existence check (anti-enumeration).
//        RateLimitBuckets.Bucket bucket = RateLimitBuckets.OTP_RESEND;
//        rateLimit.tryAcquireOrThrow(
//                bucket.key(userId + ":" + purpose),
//                bucket.capacity(),
//                bucket.refill());
//
//        // Anti-enumeration: same response for unknown / inactive / active users.
//        var userOpt = users.findById(userId);
//        if (userOpt.isEmpty() || userOpt.get().getStatus() != UserAccount.AccountStatus.ACTIVE) {
//            log.info("OTP resend: userId not found or not active (no action taken), purpose={}", purpose);
//            return null;
//        }
//
//        UserAccount user = userOpt.get();
//
//        // Issue a fresh OTP and send it by email via the notification pipeline.
//        String plaintextOtp = issueOtpForNotification(userId, purpose);
//        publishOtpNotification(user, plaintextOtp);
//
//        return devLogOtp ? plaintextOtp : null;
//    }
//
//    @Override
//    public void verifyOtp(UUID userId, OtpPurpose purpose, String submittedCode) {
//        requireNonNull(userId, "userId");
//        requireNonNull(purpose, "purpose");
//        if (submittedCode == null || submittedCode.isBlank()) {
//            throw new OtpInvalidException("OTP is required");
//        }
//
//        String otpKey = otpKey(userId, purpose);
//        String attemptsKey = attemptsKey(userId, purpose);
//
//        String storedHash = redis.opsForValue().get(otpKey);
//        if (storedHash == null) {
//            throw new OtpExpiredException("OTP expired or never issued");
//        }
//
//        String submittedHash = sha256Hex(submittedCode.trim());
//        boolean matches = MessageDigest.isEqual(
//                storedHash.getBytes(StandardCharsets.UTF_8),
//                submittedHash.getBytes(StandardCharsets.UTF_8));
//
//        if (matches) {
//            redis.delete(otpKey);
//            redis.delete(attemptsKey);
//            log.info("OTP verified: userId={} purpose={}", userId, purpose);
//            return;
//        }
//
//        Long attempts = redis.opsForValue().increment(attemptsKey);
//        if (attempts != null && attempts == 1L) {
//            redis.expire(attemptsKey, otpTtl);
//        }
//        if (attempts != null && attempts >= MAX_ATTEMPTS) {
//            redis.delete(otpKey);
//            redis.delete(attemptsKey);
//            log.warn("OTP attempts exceeded: userId={} purpose={}", userId, purpose);
//            throw new OtpAttemptsExceededException("Too many incorrect attempts");
//        }
//
//        throw new OtpInvalidException("OTP is incorrect");
//    }
//
//    @Override
//    public void clearOtp(UUID userId, OtpPurpose purpose) {
//        requireNonNull(userId, "userId");
//        requireNonNull(purpose, "purpose");
//        redis.delete(otpKey(userId, purpose));
//        redis.delete(attemptsKey(userId, purpose));
//    }
//
//    private void publishOtpNotification(UserAccount user, String plaintextOtp) {
//        if (user.getEmail() == null) {
//            log.warn("OTP notification not sent: user {} has no email on file", user.getId());
//            return;
//        }
//        try {
//            NotificationRequestedEvent event = new NotificationRequestedEvent(
//                    UUID.randomUUID(),
//                    user.getEmail(),
//                    "OTP",
//                    "EMAIL",
//                    Map.of(
//                            "otp", plaintextOtp,
//                            "expiryMinutes", String.valueOf(otpTtl.toMinutes())
//                    ),
//                    Instant.now(clock)
//            );
//            kafka.send(KafkaTopics.NOTIFICATION_REQUESTED, user.getId().toString(), event);
//            log.info("OTP notification published: userId={}", user.getId());
//        } catch (RuntimeException e) {
//            // Do NOT fail the OTP operation because the notification could
//            // not be published. The OTP is already in Redis. Log for
//            // operational visibility.
//            log.error("Failed to publish OTP notification for userId={}: {}",
//                    user.getId(), e.getMessage());
//        }
//    }
//
//    private String generateCode() {
//        int max = (int) Math.pow(10, OTP_DIGITS);
//        int n = secureRandom.nextInt(max);
//        return String.format("%0" + OTP_DIGITS + "d", n);
//    }
//
//    private static String sha256Hex(String input) {
//        try {
//            MessageDigest md = MessageDigest.getInstance("SHA-256");
//            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
//            StringBuilder sb = new StringBuilder(hash.length * 2);
//            for (byte b : hash) {
//                sb.append(String.format("%02x", b));
//            }
//            return sb.toString();
//        } catch (NoSuchAlgorithmException e) {
//            throw new IllegalStateException("SHA-256 not available", e);
//        }
//    }
//
//    private static String otpKey(UUID userId, OtpPurpose purpose) {
//        return OTP_PREFIX + userId + ":" + purpose;
//    }
//
//    private static String attemptsKey(UUID userId, OtpPurpose purpose) {
//        return ATTEMPTS_PREFIX + userId + ":" + purpose;
//    }
//
//    private static void requireNonNull(Object v, String name) {
//        if (v == null) {
//            throw new IllegalArgumentException(name + " is required");
//        }
//    }
//}


package com.votingapp.auth.service.impl;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.OtpPurpose;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.security.RateLimitBuckets;
import com.votingapp.auth.service.OtpService;
import com.votingapp.auth.service.RateLimitService;
import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.NotificationRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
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
    private final UserAccountRepository users;
    private final RateLimitService rateLimit;
    private final KafkaTemplate<String, Object> kafka;
    private final Clock clock;
    private final Duration otpTtl;
    private final boolean devLogOtp;

    public OtpServiceImpl(StringRedisTemplate redis,
                          SecureRandom secureRandom,
                          UserAccountRepository users,
                          RateLimitService rateLimit,
                          KafkaTemplate<String, Object> kafka,
                          Clock clock,
                          @Value("${app.otp.ttl:PT5M}") Duration otpTtl,
                          @Value("${app.otp.dev-log-otp:false}") boolean devLogOtp) {
        if (otpTtl.isNegative() || otpTtl.isZero()) {
            throw new IllegalArgumentException("app.otp.ttl must be positive");
        }
        this.redis = redis;
        this.secureRandom = secureRandom;
        this.users = users;
        this.rateLimit = rateLimit;
        this.kafka = kafka;
        this.clock = clock;
        this.otpTtl = otpTtl;
        this.devLogOtp = devLogOtp;
    }

    @Override
    public String issueOtp(UUID userId, OtpPurpose purpose) {
        requireNonNull(userId, "userId");
        requireNonNull(purpose, "purpose");

        String code = issueOtpInternal(userId, purpose, devLogOtp);

        // Preserve legacy contract: only return plaintext in dev-log-otp mode.
        // Callers that need the plaintext for notification must use
        // issueOtpForNotification instead.
        return devLogOtp ? code : null;
    }

    @Override
    public String issueOtpForNotification(UUID userId, OtpPurpose purpose) {
        requireNonNull(userId, "userId");
        requireNonNull(purpose, "purpose");
        return issueOtpInternal(userId, purpose, /* logInDev */ false);
    }

    private String issueOtpInternal(UUID userId, OtpPurpose purpose, boolean logInDev) {
        String code = generateCode();
        String otpKey = otpKey(userId, purpose);
        String attemptsKey = attemptsKey(userId, purpose);

        redis.opsForValue().set(otpKey, sha256Hex(code), otpTtl);
        redis.delete(attemptsKey);

        if (logInDev) {
            log.warn("");
            log.warn("*** DEV OTP for user={} purpose={}: {} ***", userId, purpose, code);
            log.warn("    Valid for {}. Do not enable dev-log-otp in production.", otpTtl);
            log.warn("");
        } else {
            log.info("OTP issued: userId={} purpose={} (plaintext not logged)", userId, purpose);
        }

        return code;
    }

    @Override
    public String resendOtp(UUID userId, OtpPurpose purpose) {
        requireNonNull(userId, "userId");
        requireNonNull(purpose, "purpose");

        // Rate limit BEFORE existence check (anti-enumeration).
        RateLimitBuckets.Bucket bucket = RateLimitBuckets.OTP_RESEND;
        rateLimit.tryAcquireOrThrow(
                bucket.key(userId + ":" + purpose),
                bucket.capacity(),
                bucket.refill());

        // Anti-enumeration: same response for unknown / inactive / active users.
        var userOpt = users.findById(userId);
        if (userOpt.isEmpty() || userOpt.get().getStatus() != UserAccount.AccountStatus.ACTIVE) {
            log.info("OTP resend: userId not found or not active (no action taken), purpose={}", purpose);
            return null;
        }

        UserAccount user = userOpt.get();

        // Issue a fresh OTP and send it by email via the notification pipeline.
        String plaintextOtp = issueOtpForNotification(userId, purpose);
        publishOtpNotification(userId, user, plaintextOtp);

        return devLogOtp ? plaintextOtp : null;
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

    private void publishOtpNotification(UUID userId, UserAccount user, String plaintextOtp) {
        if (user.getEmail() == null) {
            log.warn("OTP notification not sent: user {} has no email on file", userId);
            return;
        }
        try {
            NotificationRequestedEvent event = new NotificationRequestedEvent(
                    UUID.randomUUID(),
                    user.getEmail(),
                    "OTP",
                    "EMAIL",
                    Map.of(
                            "otp", plaintextOtp,
                            "expiryMinutes", String.valueOf(otpTtl.toMinutes())
                    ),
                    Instant.now(clock)
            );
            kafka.send(KafkaTopics.NOTIFICATION_REQUESTED, userId.toString(), event);
            log.info("OTP notification published: userId={}", userId);
        } catch (RuntimeException e) {
            // Do NOT fail the OTP operation because the notification could
            // not be published. The OTP is already in Redis. Log for
            // operational visibility.
            log.error("Failed to publish OTP notification for userId={}: {}",
                    userId, e.getMessage());
        }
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
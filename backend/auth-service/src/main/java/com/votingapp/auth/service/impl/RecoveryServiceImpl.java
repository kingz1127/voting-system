package com.votingapp.auth.service.impl;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.OtpPurpose;
import com.votingapp.auth.enums.RecoveryStage;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.security.RateLimitBuckets;
import com.votingapp.auth.service.DeviceSessionService;
import com.votingapp.auth.service.OtpService;
import com.votingapp.auth.service.RateLimitService;
import com.votingapp.auth.service.RecoveryService;
import com.votingapp.auth.util.Sha256;
import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.NotificationRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class RecoveryServiceImpl implements RecoveryService {

    private static final Logger log = LoggerFactory.getLogger(RecoveryServiceImpl.class);

    private static final String PREFIX = "auth:recovery:";
    private static final String K_USER_ID = "userId";
    private static final String K_EMAIL = "userEmail";
    private static final String K_STAGE = "stage";
    private static final String K_CREATED = "createdAt";
    private static final String K_COOLING_END = "coolingOffEndsAt";
    private static final String K_NEW_DEVICE = "newDeviceId";

    private final StringRedisTemplate redis;
    private final OtpService otpService;
    private final UserAccountRepository users;
    private final DeviceSessionService sessionService;
    private final PasswordEncoder passwordEncoder;
    private final RateLimitService rateLimit;
    private final KafkaTemplate<String, Object> kafka;
    private final Clock clock;
    private final Duration recoveryTtl;
    private final Duration coolingOff;
    private final Duration otpTtl;

    public RecoveryServiceImpl(StringRedisTemplate redis,
                               OtpService otpService,
                               UserAccountRepository users,
                               DeviceSessionService sessionService,
                               PasswordEncoder passwordEncoder,
                               RateLimitService rateLimit,
                               KafkaTemplate<String, Object> kafka,
                               Clock clock,
                               @Value("${app.recovery.ttl:P1D}") Duration recoveryTtl,
                               @Value("${app.recovery.cooling-off:PT24H}") Duration coolingOff,
                               @Value("${app.otp.ttl:PT5M}") Duration otpTtl) {
        if (recoveryTtl.isNegative() || recoveryTtl.isZero()) {
            throw new IllegalArgumentException("app.recovery.ttl must be positive");
        }
        if (coolingOff.isNegative()) {
            throw new IllegalArgumentException("app.recovery.cooling-off must not be negative");
        }
        this.redis = redis;
        this.otpService = otpService;
        this.users = users;
        this.sessionService = sessionService;
        this.passwordEncoder = passwordEncoder;
        this.rateLimit = rateLimit;
        this.kafka = kafka;
        this.clock = clock;
        this.recoveryTtl = recoveryTtl;
        this.coolingOff = coolingOff;
        this.otpTtl = otpTtl;
    }

    @Override
    public UUID startRecovery(String userEmail, String clientIpHash, String correlationId) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new IllegalArgumentException("userEmail is required");
        }

        // 1. Rate limit per IP. Runs BEFORE the email lookup so an attacker
        //    cannot enumerate accounts by rate-limiter timing differences.
        RateLimitBuckets.Bucket ipBucket = RateLimitBuckets.RECOVERY_START_IP;
        rateLimit.tryAcquireOrThrow(
                ipBucket.key(clientIpHash == null ? "" : clientIpHash),
                ipBucket.capacity(),
                ipBucket.refill());

        // 2. Look up by email, not by loginId. Recovery is email-based.
        Optional<UserAccount> userOpt = users.findByEmail(userEmail.trim().toLowerCase());

        UUID recoveryId = UUID.randomUUID();
        Instant now = Instant.now(clock);

        if (userOpt.isEmpty()) {
            // Anti-enumeration: return a UUID that looks real but corresponds
            // to no recovery record. Subsequent confirm-otp calls fail with
            // "recovery not found" (same as expired recovery).
            log.info("Recovery start: no account for email (anti-enumeration), correlationId={}",
                    correlationId);
            return recoveryId;
        }

        UserAccount user = userOpt.get();

        // 3. Rate limit per user. Do this only after email lookup — if the
        //    user does not exist, the IP limit above already applies.
        RateLimitBuckets.Bucket userBucket = RateLimitBuckets.RECOVERY_START_USER;
        rateLimit.tryAcquireOrThrow(
                userBucket.key(user.getId().toString()),
                userBucket.capacity(),
                userBucket.refill());

        // 4. Create the recovery record.
        Map<String, String> record = new HashMap<>();
        record.put(K_USER_ID, user.getId().toString());
        record.put(K_EMAIL, user.getEmail() == null ? "" : user.getEmail());
        record.put(K_STAGE, RecoveryStage.REQUESTED.name());
        record.put(K_CREATED, Long.toString(now.toEpochMilli()));

        String key = key(recoveryId);
        redis.opsForHash().putAll(key, record);
        redis.expire(key, recoveryTtl);

        // 5. Issue the OTP and send it by email via the notification pipeline.
        //    The OTP is captured here (never logged) and passed to Kafka.
        //    This is the Scope B compromise: OTPs travel through Kafka.
        //    See docs/notification-reliability.md for the Scope C plan.
        String plaintextOtp = otpService.issueOtpForNotification(
                user.getId(), OtpPurpose.RECOVERY);
        publishOtpNotification(user, plaintextOtp);

        // 6. Publish the RECOVERY_ALERT notification. This is the "someone
        //    initiated recovery on your account" email, giving the account
        //    holder a chance to notice and cancel a fraudulent attempt.
        publishRecoveryAlert(user, recoveryId);

        log.info("Recovery started: recoveryId={} userId={} correlationId={}",
                recoveryId, user.getId(), correlationId);
        return recoveryId;
    }

    @Override
    public void confirmOtp(UUID recoveryId, String otp) {
        // Rate limit BEFORE loading or checking the OTP. Same
        // rate-limit-first rationale as startRecovery.
        RateLimitBuckets.Bucket bucket = RateLimitBuckets.RECOVERY_OTP;
        rateLimit.tryAcquireOrThrow(
                bucket.key(recoveryId == null ? "" : recoveryId.toString()),
                bucket.capacity(),
                bucket.refill());

        RecoveryInfo info = loadOrThrow(recoveryId);
        if (info.stage() != RecoveryStage.REQUESTED) {
            throw new RecoveryStageException(
                    "Recovery is at stage " + info.stage() + ", expected REQUESTED");
        }
        otpService.verifyOtp(info.userId(), OtpPurpose.RECOVERY, otp);
        transition(recoveryId, RecoveryStage.OTP_VERIFIED, null);
        log.info("Recovery OTP verified: recoveryId={}", recoveryId);
    }

    @Override
    public void confirmBiometric(UUID recoveryId, String newDeviceId) {
        if (newDeviceId == null || newDeviceId.isBlank()) {
            throw new IllegalArgumentException("newDeviceId is required");
        }
        RecoveryInfo info = loadOrThrow(recoveryId);
        if (info.stage() != RecoveryStage.OTP_VERIFIED) {
            throw new RecoveryStageException(
                    "Recovery is at stage " + info.stage() + ", expected OTP_VERIFIED");
        }

        Instant now = Instant.now(clock);
        Instant coolingEnds = now.plus(coolingOff);

        String key = key(recoveryId);
        Map<String, String> update = new HashMap<>();
        update.put(K_STAGE, RecoveryStage.COOLING_OFF.name());
        update.put(K_COOLING_END, Long.toString(coolingEnds.toEpochMilli()));
        update.put(K_NEW_DEVICE, newDeviceId);
        redis.opsForHash().putAll(key, update);
        redis.expire(key, recoveryTtl.plus(coolingOff));

        log.info("Recovery biometric confirmed: recoveryId={} coolingOffEndsAt={}",
                recoveryId, coolingEnds);
    }

    @Override
    public RecoveryCompletion completeRecovery(UUID recoveryId, String newPassword) {
        if (newPassword == null || newPassword.isBlank()) {
            throw new IllegalArgumentException("newPassword is required");
        }

        RecoveryInfo info = loadOrThrow(recoveryId);
        if (info.stage() != RecoveryStage.COOLING_OFF) {
            throw new RecoveryStageException(
                    "Recovery is at stage " + info.stage() + ", expected COOLING_OFF");
        }

        Instant now = Instant.now(clock);
        if (info.coolingOffEndsAt() == null || now.isBefore(info.coolingOffEndsAt())) {
            Duration remaining = info.coolingOffEndsAt() == null
                    ? coolingOff
                    : Duration.between(now, info.coolingOffEndsAt());
            throw new CoolingOffNotElapsedException(remaining);
        }

        Map<Object, Object> raw = redis.opsForHash().entries(key(recoveryId));
        String newDeviceId = (String) raw.get(K_NEW_DEVICE);

        // 1. Reset the password.
        UserAccount user = users.findById(info.userId())
                .orElseThrow(() -> new RecoveryNotFoundException(
                        "User account no longer exists"));
        String newHash = passwordEncoder.encode(newPassword);
        user.setPasswordHash(newHash, now);
        user.resetFailedLogins(now);
        users.save(user);

        // 2. Invalidate all sessions.
        sessionService.deleteAllSessionsForUser(user.getId());

        // 3. Cleanup recovery state.
        redis.delete(key(recoveryId));

        log.info("Recovery completed: recoveryId={} userId={} passwordReset=true sessionsInvalidated=true",
                recoveryId, user.getId());

        return new RecoveryCompletion(info.userId(), info.userEmail(), newDeviceId);
    }

    @Override
    public Optional<RecoveryInfo> findRecovery(UUID recoveryId) {
        if (recoveryId == null) {
            return Optional.empty();
        }
        Map<Object, Object> raw = redis.opsForHash().entries(key(recoveryId));
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        try {
            UUID userId = UUID.fromString((String) raw.get(K_USER_ID));
            String email = (String) raw.get(K_EMAIL);
            RecoveryStage stage = RecoveryStage.valueOf((String) raw.get(K_STAGE));
            long created = Long.parseLong((String) raw.get(K_CREATED));
            String coolingEndStr = (String) raw.get(K_COOLING_END);
            Instant coolingEnds = coolingEndStr == null
                    ? null
                    : Instant.ofEpochMilli(Long.parseLong(coolingEndStr));
            return Optional.of(new RecoveryInfo(
                    recoveryId, userId, email, stage,
                    Instant.ofEpochMilli(created), coolingEnds));
        } catch (RuntimeException e) {
            log.warn("Corrupt recovery record: recoveryId={} error={}", recoveryId, e.getMessage());
            redis.delete(key(recoveryId));
            return Optional.empty();
        }
    }

    @Override
    public void cancelRecovery(UUID recoveryId) {
        if (recoveryId == null) {
            return;
        }
        RecoveryInfo info = loadOrThrow(recoveryId);
        otpService.clearOtp(info.userId(), OtpPurpose.RECOVERY);
        redis.delete(key(recoveryId));
        log.info("Recovery cancelled: recoveryId={}", recoveryId);
    }

    private void publishRecoveryAlert(UserAccount user, UUID recoveryId) {
        if (user.getEmail() == null) {
            log.warn("Recovery alert not sent: user {} has no email on file", user.getId());
            return;
        }
        try {
            NotificationRequestedEvent event = new NotificationRequestedEvent(
                    UUID.randomUUID(),
                    user.getEmail(),
                    "RECOVERY_ALERT",
                    "EMAIL",
                    Map.of(
                            "recoveryId", recoveryId.toString(),
                            "requestedAt", Instant.now(clock).toString(),
                            "coolingOffHours", String.valueOf(coolingOff.toHours())
                    ),
                    Instant.now(clock)
            );
            kafka.send(KafkaTopics.NOTIFICATION_REQUESTED, user.getId().toString(), event);
        } catch (RuntimeException e) {
            log.warn("Failed to publish RECOVERY_ALERT for recovery {}: {}",
                    recoveryId, e.getMessage());
        }
    }

    private void publishOtpNotification(UserAccount user, String plaintextOtp) {
        if (user.getEmail() == null) {
            log.warn("Recovery OTP not sent: user {} has no email on file", user.getId());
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
            kafka.send(KafkaTopics.NOTIFICATION_REQUESTED, user.getId().toString(), event);
            log.info("Recovery OTP notification published: userId={}", user.getId());
        } catch (RuntimeException e) {
            log.error("Failed to publish Recovery OTP notification for userId={}: {}",
                    user.getId(), e.getMessage());
        }
    }

    private RecoveryInfo loadOrThrow(UUID recoveryId) {
        if (recoveryId == null) {
            throw new RecoveryNotFoundException("recoveryId is required");
        }
        return findRecovery(recoveryId)
                .orElseThrow(() -> new RecoveryNotFoundException("Recovery not found or expired"));
    }

    private void transition(UUID recoveryId, RecoveryStage next, Instant coolingEndsAt) {
        Map<String, String> update = new HashMap<>();
        update.put(K_STAGE, next.name());
        if (coolingEndsAt != null) {
            update.put(K_COOLING_END, Long.toString(coolingEndsAt.toEpochMilli()));
        }
        redis.opsForHash().putAll(key(recoveryId), update);
    }

    private static String key(UUID recoveryId) {
        return PREFIX + recoveryId;
    }
}
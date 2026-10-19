package com.votingapp.auth.service.impl;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.OtpPurpose;
import com.votingapp.auth.enums.RecoveryStage;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.service.OtpService;
import com.votingapp.auth.service.RecoveryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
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
    private final Clock clock;
    private final Duration recoveryTtl;
    private final Duration coolingOff;

    public RecoveryServiceImpl(StringRedisTemplate redis,
                               OtpService otpService,
                               UserAccountRepository users,
                               Clock clock,
                               @Value("${app.recovery.ttl:P1D}") Duration recoveryTtl,
                               @Value("${app.recovery.cooling-off:PT24H}") Duration coolingOff) {
        if (recoveryTtl.isNegative() || recoveryTtl.isZero()) {
            throw new IllegalArgumentException("app.recovery.ttl must be positive");
        }
        if (coolingOff.isNegative()) {
            throw new IllegalArgumentException("app.recovery.cooling-off must not be negative");
        }
        this.redis = redis;
        this.otpService = otpService;
        this.users = users;
        this.clock = clock;
        this.recoveryTtl = recoveryTtl;
        this.coolingOff = coolingOff;
    }

    @Override
    public UUID startRecovery(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new IllegalArgumentException("userEmail is required");
        }
        UserAccount user = users.findByLoginId(userEmail)
                .orElseThrow(() -> new IllegalArgumentException("No account with that email"));

        UUID recoveryId = UUID.randomUUID();
        Instant now = Instant.now(clock);

        Map<String, String> record = new HashMap<>();
        record.put(K_USER_ID, user.getId().toString());
        record.put(K_EMAIL, userEmail);
        record.put(K_STAGE, RecoveryStage.REQUESTED.name());
        record.put(K_CREATED, Long.toString(now.toEpochMilli()));

        String key = key(recoveryId);
        redis.opsForHash().putAll(key, record);
        redis.expire(key, recoveryTtl);

        // Issue the OTP. In dev mode with AUTH_DEV_LOG_OTP=true, the plaintext
        // is logged. In production, the notification service (Batch 8) sends
        // it by email.
        otpService.issueOtp(user.getId(), OtpPurpose.RECOVERY);

        log.info("Recovery started: recoveryId={} userId={}", recoveryId, user.getId());
        return recoveryId;
    }

    @Override
    public void confirmOtp(UUID recoveryId, String otp) {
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

        // NOTE: this method does not verify biometrics. It trusts that the
        // caller (React Native client + future server-side challenge
        // verification) has done so. See ADR-011. When challenge-response is
        // implemented, this method will take and verify a signed challenge.

        Instant now = Instant.now(clock);
        Instant coolingEnds = now.plus(coolingOff);

        String key = key(recoveryId);
        Map<String, String> update = new HashMap<>();
        update.put(K_STAGE, RecoveryStage.COOLING_OFF.name());
        update.put(K_COOLING_END, Long.toString(coolingEnds.toEpochMilli()));
        update.put(K_NEW_DEVICE, newDeviceId);
        redis.opsForHash().putAll(key, update);
        // Keep the TTL at least as long as the cooling-off window.
        redis.expire(key, recoveryTtl.plus(coolingOff));

        log.info("Recovery biometric confirmed: recoveryId={} coolingOffEndsAt={}",
                recoveryId, coolingEnds);
    }

    @Override
    public RecoveryCompletion completeRecovery(UUID recoveryId) {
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

        redis.delete(key(recoveryId));
        log.info("Recovery completed: recoveryId={} userId={}", recoveryId, info.userId());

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
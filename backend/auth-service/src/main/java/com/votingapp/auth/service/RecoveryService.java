package com.votingapp.auth.service;

import com.votingapp.auth.enums.RecoveryStage;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Account recovery state machine, backed by Redis.
 *
 * Stages (see RecoveryStage enum):
 *   REQUESTED → OTP_VERIFIED → BIOMETRIC_VERIFIED → COOLING_OFF → COMPLETED
 *
 * Security properties:
 *   - The user must verify email OTP before advancing past OTP_VERIFIED.
 *   - The user must pass biometric challenge before advancing past
 *     BIOMETRIC_VERIFIED. (Biometric verification itself is client-side
 *     hardware challenge-response, deferred to the React Native batch. This
 *     service trusts that the caller has done it; the trust boundary is
 *     documented in ADR-011.)
 *   - Cooling-off period (default 24h) between BIOMETRIC_VERIFIED and
 *     COMPLETED. The user's original email is notified at REQUESTED time,
 *     giving them a window to cancel fraudulent attempts.
 *   - Recovery state is stored in Redis with TTL. There is no durable record
 *     of an in-progress recovery; if Redis restarts, recovery is lost and
 *     must be restarted. That is acceptable: the point is to force the
 *     attacker to do the full flow again.
 */
public interface RecoveryService {

    /**
     * Begin a recovery attempt. Returns the recovery id. The OTP is issued
     * via OtpService; in dev with AUTH_DEV_LOG_OTP=true the plaintext is
     * available in logs.
     *
     * @param userEmail email of the user seeking recovery
     * @return recovery id
     */
    UUID startRecovery(String userEmail, String clientIpHash, String correlationId);

    /**
     * Verify the OTP for a recovery. Moves stage from REQUESTED to
     * OTP_VERIFIED on success.
     */
    void confirmOtp(UUID recoveryId, String otp);

    /**
     * Confirm biometric re-enrollment on the new device. Moves stage from
     * OTP_VERIFIED to BIOMETRIC_VERIFIED and starts the cooling-off timer.
     *
     * IMPORTANT: this method does not itself verify biometrics. It trusts
     * the caller. Biometric verification is implemented in the React Native
     * client and the corresponding server-side challenge verification is
     * deferred to a later batch (see ADR-011).
     */
    void confirmBiometric(UUID recoveryId, String newDeviceId);

    /**
     * Complete the recovery. Only allowed if the cooling-off period has
     * elapsed. Moves stage to COMPLETED and deletes the recovery state.
     *
     * @return the new session data (device id and user id) that the caller
     *         should use to issue new credentials
     */
    RecoveryCompletion completeRecovery(UUID recoveryId, String newPassword);

    /**
     * Look up the current stage of a recovery. Returns empty if the recovery
     * does not exist or has expired.
     */
    Optional<RecoveryInfo> findRecovery(UUID recoveryId);

    /**
     * Cancel a recovery. Used if the user logs in successfully via normal
     * means, invalidating any in-progress recovery attempt.
     */
    void cancelRecovery(UUID recoveryId);

    /**
     * Current state of a recovery attempt.
     */
    record RecoveryInfo(
            UUID recoveryId,
            UUID userId,
            String userEmail,
            RecoveryStage stage,
            Instant createdAt,
            Instant coolingOffEndsAt  // null until BIOMETRIC_VERIFIED
    ) {}

    /**
     * Result of a successful completion.
     */
    record RecoveryCompletion(
            UUID userId,
            String userEmail,
            String newDeviceId
    ) {}

    class RecoveryNotFoundException extends RuntimeException {
        public RecoveryNotFoundException(String m) { super(m); }
    }

    class RecoveryStageException extends RuntimeException {
        public RecoveryStageException(String m) { super(m); }
    }

    class CoolingOffNotElapsedException extends RuntimeException {
        private final Duration remaining;
        public CoolingOffNotElapsedException(Duration remaining) {
            super("Cooling-off period has not elapsed");
            this.remaining = remaining;
        }
        public Duration getRemaining() { return remaining; }
    }
}
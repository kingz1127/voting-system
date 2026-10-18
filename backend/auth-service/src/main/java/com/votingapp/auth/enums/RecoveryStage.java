package com.votingapp.auth.enums;

/**
 * Stages of an account recovery flow.
 *
 * REQUESTED           — user has initiated recovery; email OTP not yet verified.
 * OTP_VERIFIED        — email OTP verified; awaiting biometric re-enrollment.
 * BIOMETRIC_VERIFIED  — biometric challenge passed; cooling-off timer started.
 * COOLING_OFF         — waiting period (default 24h) before recovery completes.
 * COMPLETED           — recovery finalized; user can log in on the new device.
 *
 * Recorded in Redis with a TTL matching the cooling-off period. Do not persist
 * to PostgreSQL — the recovery state is ephemeral by design, so that a
 * compromised database backup cannot be used to short-circuit a recovery.
 *
 * Added in Batch 3.2 for use by RecoveryService in Batch 3.3.
 */
public enum RecoveryStage {
    REQUESTED,
    OTP_VERIFIED,
    BIOMETRIC_VERIFIED,
    COOLING_OFF,
    COMPLETED
}
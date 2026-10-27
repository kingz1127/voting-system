package com.votingapp.auth.service;

import com.votingapp.auth.enums.OtpPurpose;

import java.util.UUID;

/**
 * One-time codes for registration, login, and recovery. Backed by Redis.
 *
 * Security model:
 *   - OTP is 6 digits, cryptographically random.
 *   - Only a SHA-256 hash of the OTP is stored. The plaintext never leaves
 *     the service's memory.
 *   - TTL is 5 minutes.
 *   - Max 5 verification attempts per code; on the 6th attempt, the code is
 *     deleted and OtpAttemptsExceededException is thrown.
 *   - Successful verification deletes the code immediately (single use).
 *   - Attempts counter is reset when a new OTP is issued for the same purpose.
 *
 * In dev (`AUTH_DEV_LOG_OTP=true`), the plaintext is logged so a developer can
 * copy it without email setup. In production, the plaintext is sent by the
 * notification service (Batch 8).
 */
public interface OtpService {

    /**
     * Issue a new OTP for the given user and purpose. Replaces any existing
     * OTP for the same user and purpose. Returns the plaintext ONLY when
     * AUTH_DEV_LOG_OTP=true; otherwise returns null and the caller is
     * expected to send the OTP by email.
     *
     * The plaintext is returned as a String (not char[]) for simplicity.
     * In production, the caller discards it after handing it to the
     * notification service, so its lifetime is short and bounded.
     */
    String issueOtp(UUID userId, OtpPurpose purpose);

    /**
     * Verify a submitted OTP. Throws:
     *   - OtpExpiredException if no OTP exists (expired or never issued)
     *   - OtpInvalidException if the code is wrong
     *   - OtpAttemptsExceededException if 5 wrong attempts have been made
     *
     * On success, deletes the OTP and resets the attempts counter.
     */
    void verifyOtp(UUID userId, OtpPurpose purpose, String submittedCode);

    String resendOtp(UUID userId, OtpPurpose purpose);
    /**
     * Delete any OTP for the given user and purpose. Used when a flow is
     * abandoned or a user logs in successfully via another factor.
     */
    void clearOtp(UUID userId, OtpPurpose purpose);

    class OtpExpiredException extends RuntimeException {
        public OtpExpiredException(String message) { super(message); }
    }

    class OtpInvalidException extends RuntimeException {
        public OtpInvalidException(String message) { super(message); }
    }

    class OtpAttemptsExceededException extends RuntimeException {
        public OtpAttemptsExceededException(String message) { super(message); }
    }
}
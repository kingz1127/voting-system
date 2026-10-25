package com.votingapp.identity.service;

import com.votingapp.identity.dto.IdentityEmailVerificationRequest;
import com.votingapp.identity.dto.IdentityEmailVerificationResponse;
import com.votingapp.identity.dto.IdentityEmailResendResponse;
import com.votingapp.identity.entity.IdentityRegistration;

import java.util.UUID;

/**
 * Manages the email verification lifecycle:
 *   1. Registration issues an OTP.
 *   2. User submits the OTP.
 *   3. On success, the identity transitions to EMAIL_VERIFIED.
 *
 * <p>Boundaries:
 * <ul>
 *   <li>Email verification ≠ identity verification. The former confirms
 *       the user controls the email address. The latter is a separate
 *       workflow managed by voter-service after the user submits a voter
 *       application with additional evidence.</li>
 *   <li>A successful email verification does NOT grant voting eligibility
 *       and does NOT make the identity APPROVED.</li>
 * </ul>
 */
public interface EmailVerificationService {

    /**
     * Verify an OTP submitted by the user.
     *
     * @throws IdentityNotFoundException    if the AIN does not exist
     * @throws IdentityNotPendingException  if the identity is not in
     *         PENDING_EMAIL_VERIFICATION state (already verified, revoked, etc.)
     * @throws OtpExpiredException          if no active token exists
     * @throws OtpInvalidException          if the OTP does not match
     * @throws OtpAttemptsExceededException if 5 wrong attempts have been made
     *         on the current token (the token is deleted; a new one must be
     *         requested)
     */
    IdentityEmailVerificationResponse verify(IdentityEmailVerificationRequest request);

    /**
     * Re-issue a fresh OTP for an identity in PENDING_EMAIL_VERIFICATION state.
     * Rate-limited: at most 3 issues per identity per hour.
     *
     * <p>Always returns success, even if the identity does not exist.
     * This prevents account enumeration via the resend endpoint.
     *
     * @throws ResendRateLimitExceededException if 3 issues were already
     *         made in the last hour
     */
    IdentityEmailResendResponse resend(UUID identityId, String correlationId);

    void issueInitialOtp(IdentityRegistration finalEntity, String correlationId);
}
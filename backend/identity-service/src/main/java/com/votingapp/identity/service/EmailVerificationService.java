package com.votingapp.identity.service;

import com.votingapp.identity.dto.IdentityEmailVerificationRequest;
import com.votingapp.identity.dto.IdentityEmailVerificationResponse;
import com.votingapp.identity.dto.IdentityEmailResendResponse;
import com.votingapp.identity.entity.IdentityRegistration;

import java.util.UUID;

/**
 * Manages the email verification lifecycle.
 *
 * <p>Email verification confirms the user controls the registered email
 * address. It is distinct from identity verification (which is managed
 * by voter-service and confirms the person matches the identity record).
 *
 * <p>A successful email verification does NOT grant voting eligibility
 * and does NOT make the identity APPROVED.
 */
public interface EmailVerificationService {

    IdentityEmailVerificationResponse verify(IdentityEmailVerificationRequest request);

    IdentityEmailResendResponse resend(UUID identityId, String correlationId);

    /**
     * Issues the initial email-verification OTP for a newly-registered
     * identity. Called by IdentityRegistrationServiceImpl inside the
     * registration transaction so that the identity row, the OTP row, and
     * the notification.requested event are committed atomically.
     */
    void issueInitialOtp(IdentityRegistration identity, String correlationId);
}
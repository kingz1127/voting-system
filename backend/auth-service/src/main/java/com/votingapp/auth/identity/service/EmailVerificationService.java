package com.votingapp.auth.identity.service;

import com.votingapp.auth.identity.dto.IdentityEmailResendResponse;
import com.votingapp.auth.identity.dto.IdentityEmailVerificationRequest;
import com.votingapp.auth.identity.dto.IdentityEmailVerificationResponse;
import com.votingapp.auth.identity.entity.IdentityRegistration;
import java.util.UUID;

public interface EmailVerificationService {
    IdentityEmailVerificationResponse verify(IdentityEmailVerificationRequest request);
    IdentityEmailResendResponse resend(UUID identityId, String correlationId);
    void issueInitialOtp(IdentityRegistration identity, String correlationId);
}
package com.votingapp.auth.identity.service;

import com.votingapp.auth.identity.dto.IdentityVerificationRequest;
import com.votingapp.auth.identity.dto.IdentityVerificationResponse;

public interface IdentityVerificationService {
    IdentityVerificationResponse verify(IdentityVerificationRequest request);
}
package com.votingapp.auth.identity.service;

import com.votingapp.auth.identity.dto.IdentityRegistrationRequest;
import com.votingapp.auth.identity.dto.IdentityRegistrationResponse;

public interface IdentityRegistrationService {
    IdentityRegistrationResponse register(IdentityRegistrationRequest request, String correlationId);
}
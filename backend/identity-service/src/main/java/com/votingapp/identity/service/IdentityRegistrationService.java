package com.votingapp.identity.service;

import com.votingapp.identity.dto.IdentityRegistrationRequest;
import com.votingapp.identity.dto.IdentityRegistrationResponse;

public interface IdentityRegistrationService {

    /**
     * Register a new identity and issue an App Identity Number.
     *
     * @param request       validated request body
     * @param correlationId inbound X-Correlation-Id header if present; may be null
     * @return the issued identity summary
     * @throws IllegalArgumentException if the age gate rejects the applicant
     */
    IdentityRegistrationResponse register(IdentityRegistrationRequest request, String correlationId);
}
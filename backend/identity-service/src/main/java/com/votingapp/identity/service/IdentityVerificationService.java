package com.votingapp.identity.service;

import com.votingapp.identity.dto.IdentityVerificationRequest;
import com.votingapp.identity.dto.IdentityVerificationResponse;

/**
 * Internal cross-check endpoint used by voter-service during voter
 * registration. Do not expose this outside the internal network.
 *
 * The current implementation performs only NAME matching. Facial matching
 * is not implemented (see IdentityVerificationDecision.MANUAL_REVIEW).
 */
public interface IdentityVerificationService {

    IdentityVerificationResponse verify(IdentityVerificationRequest request);
}
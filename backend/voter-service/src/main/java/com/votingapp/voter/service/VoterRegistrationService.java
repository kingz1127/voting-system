package com.votingapp.voter.service;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.entity.VoterProfile;

import java.util.UUID;

/**
 * Voter registration. Creates a new voter profile in PENDING_VERIFICATION
 * status. Verification is a separate Admin action (see VerificationReviewService).
 *
 * Note: registration does NOT cross-check with identity-service in this
 * batch. That cross-check is added in Batch 5.3. For now, registration
 * trusts that the caller (via the gateway) has already verified that they
 * hold the app identity number they are presenting. This is a documented
 * limitation.
 */
public interface VoterRegistrationService {

    /**
     * Register a voter profile.
     *
     * @throws IllegalStateException if a profile already exists for this
     *         userId or this appIdentityNumber
     * @throws IllegalArgumentException if any field is invalid
     */
    VoterProfile register(UUID userId,
                          String appIdentityNumber,
                          String fullName,
                          NigerianState registeredState,
                          String registeredLga,
                          String registeredWard);
}
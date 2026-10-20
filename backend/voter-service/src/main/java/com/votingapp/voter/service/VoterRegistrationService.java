package com.votingapp.voter.service;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.entity.VoterProfile;

import java.util.UUID;

/**
 * Voter registration. Creates a new voter profile in PENDING_VERIFICATION
 * status.
 *
 * Registration flow:
 *   1. Cross-check the submitted name + selfie against identity-service's
 *      record for the given appIdentityNumber.
 *   2. If the identity-service returns NOT_FOUND or NAME_MISMATCH, registration
 *      is rejected before any row is written.
 *   3. If MANUAL_REVIEW or MATCH, the profile is created with status
 *      PENDING_VERIFICATION and enters the admin review queue.
 *
 * The cross-check is fail-closed: if identity-service is unreachable, times
 * out, or returns an unexpected response, registration fails with a
 * service-unavailable error. Registration must not silently proceed without
 * verifying the identity.
 */
public interface VoterRegistrationService {

    /**
     * Register a voter profile.
     *
     * @param userId             auth-service user id (from JWT / gateway header)
     * @param appIdentityNumber  the AIN the voter is presenting
     * @param fullName           name as typed on the registration form
     * @param registeredState    state of registration
     * @param registeredLga      LGA of registration
     * @param registeredWard     ward of registration
     * @param selfieRef          reference to the freshly captured selfie
     *                           (used by identity-service, not stored here)
     *
     * @throws IllegalArgumentException if the identity record is not found or
     *         any input is invalid
     * @throws IllegalStateException if a profile already exists for this user
     *         or this AIN, or the identity name does not match
     * @throws com.votingapp.voter.client.IdentityServiceClient.IdentityServiceUnavailableException
     *         if the identity check could not be performed
     */
    VoterProfile register(UUID userId,
                          String appIdentityNumber,
                          String fullName,
                          NigerianState registeredState,
                          String registeredLga,
                          String registeredWard,
                          String selfieRef);
}
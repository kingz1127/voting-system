package com.votingapp.ballot.client;

import com.votingapp.common.enums.NigerianState;

import java.util.UUID;

/**
 * Client for voter-service. Used during ballot generation and vote casting
 * to fetch the voter's registered jurisdiction.
 *
 * Fail-closed: if voter-service is unreachable or returns an error,
 * ballot generation and vote casting fail. We do NOT fall back to
 * "assume verified" or "assume eligible" — that would be a security hole.
 */
public interface VoterServiceClient {

    /**
     * Fetch the caller's voter profile. Returns null if no profile exists
     * (the voter has not completed registration).
     *
     * @throws VoterServiceUnavailableException if voter-service is unreachable
     *         or returns an unexpected response.
     */
    VoterProfileSnapshot getMyProfile(UUID voterId);

    record VoterProfileSnapshot(
            UUID voterId,
            String appIdentityNumber,
            NigerianState registeredState,
            String registeredLga,
            String registeredWard,
            String senatorialDistrict,    // may be null
            String federalConstituency,   // may be null
            String verificationStatus     // "PENDING_VERIFICATION", "APPROVED", "REJECTED"
    ) {}

    class VoterServiceUnavailableException extends RuntimeException {
        public VoterServiceUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
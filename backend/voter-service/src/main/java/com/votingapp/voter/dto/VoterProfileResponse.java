package com.votingapp.voter.dto;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.enums.VerificationStatus;

import java.time.Instant;
import java.util.UUID;

public record VoterProfileResponse(
        UUID id,
        String appIdentityNumber,
        String fullName,
        NigerianState registeredState,
        String registeredLga,
        String registeredWard,
        String senatorialDistrict,
        String federalConstituency,
        VerificationStatus verificationStatus,
        Instant verifiedAt,
        String rejectionReason,
        Instant createdAt
) {}
package com.votingapp.voter.dto;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.enums.VerificationStatus;

import java.time.Instant;
import java.util.UUID;

public record VoterProfileResponse(
        UUID id,
        String appIdentityNumber,
        String voterId,
        String fullName,
        String dateOfBirth,
        NigerianState registeredState,
        String registeredLga,
        String registeredWard,
        String senatorialDistrict,
        String federalConstituency,
        VerificationStatus verificationStatus,
        boolean isDuplicateSuspect,
        Double duplicateRiskScore,
        UUID suspectedOriginalId,
        String suspectedOriginalVoterId,
        String duplicateReason,
        Instant verifiedAt,
        String rejectionReason,
        Instant createdAt,
        boolean hasSelfie   // NEW: true when a photo is stored. Never expose the storage path.
) {}
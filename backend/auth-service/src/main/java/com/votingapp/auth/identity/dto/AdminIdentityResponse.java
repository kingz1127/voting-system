package com.votingapp.auth.identity.dto;

import com.votingapp.auth.identity.entity.IdentityRegistration;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Support-desk view of an identity registration. Excludes the selfie reference. */
public record AdminIdentityResponse(
        UUID id,
        String appIdentityNumber,
        String fullName,
        LocalDate dateOfBirth,
        String email,
        String stateOfOrigin,
        String lgaOfOrigin,
        String stateOfResidence,
        String status,
        Instant createdAt,
        Instant emailVerifiedAt,
        int emailVerificationAttempts,
        String reviewNote,
        UUID reviewedBy,
        Instant reviewedAt
) {
    public static AdminIdentityResponse from(IdentityRegistration i) {
        return new AdminIdentityResponse(
                i.getId(),
                i.getAppIdentityNumber(),
                i.getFullName(),
                i.getDateOfBirth(),
                i.getEmail(),
                i.getStateOfOrigin().name(),
                i.getLgaOfOrigin(),
                i.getStateOfResidence().name(),
                i.getStatus().name(),
                i.getCreatedAt(),
                i.getEmailVerifiedAt(),
                i.getEmailVerificationAttempts(),
                i.getReviewNote(),
                i.getReviewedBy(),
                i.getReviewedAt());
    }
}

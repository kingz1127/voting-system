package com.votingapp.election.candidate.dto;

import com.votingapp.election.candidate.enums.CandidateStatus;

import java.time.Instant;
import java.util.UUID;

public record CandidateResponse(
        UUID id,
        String name,
        UUID partyId,
        UUID officeId,
        UUID electionCycleId,
        String jurisdictionValue,
        String photoRef,
        String manifesto,
        CandidateStatus status,
        UUID registeredByAdminId,
        UUID approvedByAdminId,
        Instant approvedAt,
        String rejectionReason,
        Instant createdAt,
        Instant updatedAt
) {}
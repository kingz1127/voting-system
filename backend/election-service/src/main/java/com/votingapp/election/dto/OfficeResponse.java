package com.votingapp.election.dto;

import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;

import java.time.Instant;
import java.util.UUID;

public record OfficeResponse(
        UUID id,
        UUID electionCycleId,
        OfficeType type,
        JurisdictionLevel jurisdictionLevel,
        String jurisdictionValue,
        Instant createdAt,
        Instant updatedAt
) {}
package com.votingapp.election.dto;

import com.votingapp.election.enums.ClosureKind;
import com.votingapp.election.enums.ElectionStatus;

import java.time.Instant;
import java.util.UUID;

public record ElectionCycleResponse(
        UUID id,
        int year,
        Instant startDateTime,
        Instant endDateTime,
        ElectionStatus status,
        Instant closedAt,
        UUID closedBy,
        String closeReason,
        ClosureKind closureKind,
        Instant createdAt,
        Instant updatedAt
) {}
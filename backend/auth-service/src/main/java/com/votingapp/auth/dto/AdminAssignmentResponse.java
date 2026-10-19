package com.votingapp.auth.dto;

import com.votingapp.auth.enums.AdminScopeType;

import java.time.Instant;
import java.util.UUID;

public record AdminAssignmentResponse(
        UUID id,
        UUID adminId,
        String adminLoginId,
        AdminScopeType scopeType,
        String scopeValue,
        UUID assignedById,
        String assignedByLoginId,
        Instant assignedAt,
        Instant revokedAt,
        String notes
) {}
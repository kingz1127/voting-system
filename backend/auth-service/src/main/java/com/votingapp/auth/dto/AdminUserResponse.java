package com.votingapp.auth.dto;

import com.votingapp.auth.enums.AdminScopeType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response body for GET /admin/users and GET /admin/users/{userId}.
 */
public record AdminUserResponse(
        UUID userId,
        String loginId,
        String email,
        String status,
        boolean firstLoginCompleted,
        List<Scope> activeScopes,
        Instant createdAt,
        Instant updatedAt
) {
    public record Scope(
            UUID assignmentId,
            AdminScopeType scopeType,
            String scopeValue,
            Instant assignedAt,
            String notes
    ) {}
}
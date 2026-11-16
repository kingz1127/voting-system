package com.votingapp.notification.audit.dto;

import com.votingapp.notification.audit.enums.AuditActionType;
import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID eventId,
        UUID actorId,
        String actorRole,
        AuditActionType actionType,
        UUID targetId,
        String reason,
        String metadata,
        Instant occurredAt
) {}
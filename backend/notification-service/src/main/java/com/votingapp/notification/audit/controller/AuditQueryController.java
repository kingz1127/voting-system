package com.votingapp.notification.audit.controller;

import com.votingapp.notification.audit.dto.AuditLogResponse;
import com.votingapp.notification.audit.entity.AuditLogEntry;
import com.votingapp.notification.audit.enums.AuditActionType;
import com.votingapp.notification.audit.service.AuditQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(path = "/audit", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Audit", description = "Audit query (SUPER_ADMIN only)")
public class AuditQueryController {

    private final AuditQueryService service;

    public AuditQueryController(AuditQueryService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Query the audit log")
    public List<AuditLogResponse> query(
            @RequestParam(required = false) AuditActionType actionType,
            @RequestParam(required = false) UUID actorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        Page<AuditLogEntry> result = service.query(actionType, actorId, PageRequest.of(safePage, safeSize));

        return result.getContent().stream()
                .map(e -> new AuditLogResponse(
                        e.getEventId(), e.getActorId(), e.getActorRole(),
                        e.getActionType(), e.getTargetId(), e.getReason(),
                        e.getMetadata(), e.getOccurredAt()))
                .toList();
    }
}
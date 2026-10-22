package com.votingapp.audit.controller;

import com.votingapp.audit.dto.AuditLogResponse;
import com.votingapp.audit.entity.AuditLogEntry;
import com.votingapp.audit.enums.AuditActionType;
import com.votingapp.audit.service.AuditQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(path = "/audit", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Audit", description = "Read-only audit log query (SUPER_ADMIN only)")
public class AuditQueryController {

    private static final int MAX_PAGE_SIZE = 100;

    private final AuditQueryService service;

    public AuditQueryController(AuditQueryService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            summary = "Query the audit log",
            description = "Read-only. Requires SUPER_ADMIN role. Returns paginated entries ordered by occurredAt descending."
    )
    @ApiResponse(responseCode = "200", description = "Page of audit entries")
    public List<AuditLogResponse> query(
            @RequestParam(required = false) AuditActionType actionType,
            @RequestParam(required = false) UUID actorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        Page<AuditLogEntry> result = service.query(actionType, actorId, pageable);

        return result.getContent().stream().map(this::toResponse).toList();
    }

    private AuditLogResponse toResponse(AuditLogEntry e) {
        return new AuditLogResponse(
                e.getEventId(), e.getActorId(), e.getActorRole(),
                e.getActionType(), e.getTargetId(), e.getReason(),
                e.getMetadata(), e.getOccurredAt());
    }
}
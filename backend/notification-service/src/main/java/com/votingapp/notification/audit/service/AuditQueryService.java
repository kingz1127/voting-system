package com.votingapp.notification.audit.service;

import com.votingapp.notification.audit.entity.AuditLogEntry;
import com.votingapp.notification.audit.enums.AuditActionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.UUID;

public interface AuditQueryService {
    Page<AuditLogEntry> query(AuditActionType actionType, UUID actorId, Pageable pageable);
}
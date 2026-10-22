package com.votingapp.audit.service.impl;

import com.votingapp.audit.entity.AuditLogEntry;
import com.votingapp.audit.enums.AuditActionType;
import com.votingapp.audit.repository.AuditLogEntryRepository;
import com.votingapp.audit.service.AuditQueryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuditQueryServiceImpl implements AuditQueryService {

    private final AuditLogEntryRepository repository;

    public AuditQueryServiceImpl(AuditLogEntryRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AuditLogEntry> query(AuditActionType actionType, UUID actorId, Pageable pageable) {
        if (actionType != null && actorId != null) {
            // Not supported in Batch 8.3 — return all filtered by one dimension.
            throw new IllegalArgumentException(
                    "Provide either actionType or actorId, not both");
        }
        if (actionType != null) {
            return repository.findByActionTypeOrderByOccurredAtDesc(actionType, pageable);
        }
        if (actorId != null) {
            return repository.findByActorIdOrderByOccurredAtDesc(actorId, pageable);
        }
        return repository.findAllByOrderByOccurredAtDesc(pageable);
    }
}
package com.votingapp.notification.audit.repository;

import com.votingapp.notification.audit.entity.AuditLogEntry;
import com.votingapp.notification.audit.enums.AuditActionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AuditLogEntryRepository extends JpaRepository<AuditLogEntry, UUID> {
    Page<AuditLogEntry> findByActionTypeOrderByOccurredAtDesc(AuditActionType actionType, Pageable pageable);
    Page<AuditLogEntry> findByActorIdOrderByOccurredAtDesc(UUID actorId, Pageable pageable);
    Page<AuditLogEntry> findAllByOrderByOccurredAtDesc(Pageable pageable);
    boolean existsByEventId(UUID eventId);
}
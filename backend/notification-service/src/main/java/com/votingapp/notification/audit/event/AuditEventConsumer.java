package com.votingapp.notification.audit.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.AuditLogEvent;
import com.votingapp.notification.audit.entity.AuditLogEntry;
import com.votingapp.notification.audit.enums.AuditActionType;
import com.votingapp.notification.audit.repository.AuditLogEntryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Component
public class AuditEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(AuditEventConsumer.class);

    private final AuditLogEntryRepository repository;
    private final ObjectMapper objectMapper;

    public AuditEventConsumer(AuditLogEntryRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaTopics.AUDIT_LOG, groupId = "notification-audit-service")
    public void onAuditLog(AuditLogEvent event, Acknowledgment ack) {
        try {
            if (repository.existsByEventId(event.eventId())) {
                ack.acknowledge();
                return;
            }

            AuditActionType actionType;
            try {
                actionType = AuditActionType.valueOf(event.actionType());
            } catch (IllegalArgumentException e) {
                log.warn("Unknown audit action type: {}", event.actionType());
                ack.acknowledge();
                return;
            }

            String metadataJson = null;
            if (event.metadata() != null && !event.metadata().isEmpty()) {
                try {
                    metadataJson = objectMapper.writeValueAsString(event.metadata());
                } catch (JsonProcessingException ignored) {}
            }

            AuditLogEntry entry = new AuditLogEntry(
                    event.eventId(), event.actorId(), event.actorRole(),
                    actionType, event.targetId(), event.reason(),
                    metadataJson, event.occurredAt());
            repository.saveAndFlush(entry);
            ack.acknowledge();
        } catch (RuntimeException e) {
            log.error("Failed to process audit event {}: {}", event.eventId(), e.getMessage());
        }
    }
}
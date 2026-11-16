package com.votingapp.election.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.AuditLogEvent;
import com.votingapp.common.events.ElectionStatusChangedEvent;
import com.votingapp.election.entity.ElectionOutbox;
import com.votingapp.election.repository.ElectionOutboxRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Writes events to the outbox. MANDATORY propagation: it must be called inside
 * the transaction that changes the election state, so the state change and the
 * event commit (or roll back) together.
 */
@Component
public class ElectionEventRecorder {

    private final ElectionOutboxRepository outbox;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public ElectionEventRecorder(ElectionOutboxRepository outbox, ObjectMapper objectMapper, Clock clock) {
        this.outbox = outbox;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordClosed(UUID cycleId, String closureKind, Instant closedAt, UUID actorId, String reason) {
        ElectionStatusChangedEvent event = new ElectionStatusChangedEvent(
                cycleId,
                ElectionStatusChangedEvent.STATUS_CLOSED,
                closureKind,
                closedAt,
                actorId,
                reason,
                Instant.now(clock));
        enqueue(KafkaTopics.ELECTION_STATUS_CHANGED, cycleId.toString(),
                ElectionStatusChangedEvent.class.getName(), event);
    }

    /** Permanent, non-wipeable record of who force-closed what (audit-service keeps it). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordForceCloseAudit(UUID cycleId, UUID actorId, String reason) {
        AuditLogEvent event = new AuditLogEvent(
                UUID.randomUUID(),
                actorId,
                "SUPER_ADMIN",
                "ELECTION_FORCE_CLOSED",
                cycleId,
                reason,
                Map.of("closureKind", ElectionStatusChangedEvent.KIND_FORCED),
                Instant.now(clock));
        enqueue(KafkaTopics.AUDIT_LOG, cycleId.toString(), AuditLogEvent.class.getName(), event);
    }

    private void enqueue(String topic, String key, String typeId, Object event) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize " + typeId, e);
        }
        outbox.save(new ElectionOutbox(topic, key, typeId, payload, Instant.now(clock)));
    }
}

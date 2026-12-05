package com.votingapp.election.service;

import com.votingapp.election.entity.ElectionCycle;
import com.votingapp.election.enums.ElectionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ElectionCycleService {

    /**
     * Create a new election cycle in SCHEDULED state.
     */
    ElectionCycle createCycle(int year, Instant startDateTime, Instant endDateTime);

    /**
     * Find a cycle by id. Throws if not found.
     */
    ElectionCycle findById(UUID id);

    /**
     * Paginated list of cycles filtered by status (null for all).
     */
    Page<ElectionCycle> list(ElectionStatus status, Pageable pageable);

    /**
     * List cycles filtered by status (null for all) — kept for backward compatibility.
     */
    default List<ElectionCycle> list(ElectionStatus status) {
        return list(status, Pageable.unpaged()).getContent();
    }

    /**
     * Force-close by Super Admin. Requires a reason. Records closer, reason,
     * timestamp. Rejects already-CLOSED cycles and self-closing an election
     * that is not yet in ACTIVE or SCHEDULED state.
     */
    ElectionCycle forceClose(UUID cycleId, UUID closerId, String reason);

    /**
     * Called by ElectionCloseJob. Activates SCHEDULED cycles whose start has
     * passed, and closes ACTIVE cycles whose end has passed. Returns a summary
     * of transitions applied.
     */
    ClosureSummary runScheduledTransitions();

    record ClosureSummary(int activated, int closed) {}
}
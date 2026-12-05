package com.votingapp.election.service.impl;

import com.votingapp.common.events.ElectionStatusChangedEvent;
import com.votingapp.election.candidate.entity.Candidate;
import com.votingapp.election.candidate.repository.CandidateRepository;
import com.votingapp.election.entity.ElectionCycle;
import com.votingapp.election.enums.ClosureKind;
import com.votingapp.election.enums.ElectionStatus;
import com.votingapp.election.event.ElectionEventRecorder;
import com.votingapp.election.repository.ElectionCycleRepository;
import com.votingapp.election.service.ElectionCycleService;
import com.votingapp.election.storage.UploadStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
public class ElectionCycleServiceImpl implements ElectionCycleService {

    private static final Logger log = LoggerFactory.getLogger(ElectionCycleServiceImpl.class);

    private final ElectionCycleRepository repository;
    private final Clock clock;
    private final CandidateRepository candidateRepository;
    private final UploadStorage uploads;
    private final ElectionEventRecorder events;

    public ElectionCycleServiceImpl(ElectionCycleRepository repository,
                                    Clock clock,
                                    CandidateRepository candidateRepository,
                                    UploadStorage uploads,
                                    ElectionEventRecorder events) {
        this.repository = repository;
        this.clock = clock;
        this.candidateRepository = candidateRepository;
        this.uploads = uploads;
        this.events = events;
    }

    @Override
    @Transactional
    public ElectionCycle createCycle(int year, Instant startDateTime, Instant endDateTime) {
        Instant now = Instant.now(clock);
        ElectionCycle cycle = new ElectionCycle(year, startDateTime, endDateTime, now);
        ElectionCycle saved = repository.saveAndFlush(cycle);
        log.info("Election cycle created: id={} year={} starts={} ends={}",
                saved.getId(), year, startDateTime, endDateTime);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public ElectionCycle findById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Election cycle not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ElectionCycle> list(ElectionStatus status, Pageable pageable) {
        if (status == null) {
            return repository.findAll(pageable);
        }
        return repository.findByStatus(status, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ElectionCycle> list(ElectionStatus status) {
        if (status == null) {
            return repository.findAll();
        }
        return repository.findByStatus(status);
    }

    /**
     * Force-close by a Super Admin. In ONE transaction:
     *  1. marks the cycle CLOSED / FORCED (the cycle row itself is kept, with
     *     closedBy and closeReason, so everyone can see it was force-closed);
     *  2. deletes every candidate of the cycle;
     *  3. queues "closed/FORCED" so ballot, tally and live-results wipe votes,
     *     counts and live snapshots (outbox: delivered even if Kafka is down);
     *  4. queues a permanent audit record;
     * and AFTER the commit deletes the candidates' uploaded photos.
     */
    @Override
    @Transactional
    public ElectionCycle forceClose(UUID cycleId, UUID closerId, String reason) {
        ElectionCycle cycle = repository.findById(cycleId)
                .orElseThrow(() -> new IllegalArgumentException("Election cycle not found"));
        Instant now = Instant.now(clock);
        cycle.forceClose(closerId, reason, now);
        ElectionCycle saved = repository.saveAndFlush(cycle);

        List<String> photoRefs = candidateRepository.findByElectionCycleId(cycleId).stream()
                .map(Candidate::getPhotoRef)
                .filter(Objects::nonNull)
                .toList();
        int removed = candidateRepository.deleteAllByElectionCycle(cycleId);

        events.recordClosed(cycleId, ElectionStatusChangedEvent.KIND_FORCED, now, closerId, saved.getCloseReason());
        events.recordForceCloseAudit(cycleId, closerId, saved.getCloseReason());
        deleteFilesAfterCommit(photoRefs);

        log.warn("Election cycle force-closed and wiped: id={} by={} reason={} candidatesRemoved={} photos={}",
                cycleId, closerId, reason, removed, photoRefs.size());
        return saved;
    }

    @Override
    @Transactional
    public ClosureSummary runScheduledTransitions() {
        Instant now = Instant.now(clock);
        int activated = repository.activateScheduledElections(now);

        // Read the due ids first: the bulk UPDATE below does not tell us which rows it closed.
        List<UUID> dueIds = repository.findDueActiveIds(now);
        int closed = repository.closeDueActiveElections(now);

        if (closed > 0) {
            for (ElectionCycle c : repository.findAllById(dueIds)) {
                boolean closedByThisRun = c.getStatus() == ElectionStatus.CLOSED
                        && c.getClosureKind() == ClosureKind.SCHEDULED
                        && now.equals(c.getClosedAt());
                if (closedByThisRun) {
                    events.recordClosed(c.getId(), ElectionStatusChangedEvent.KIND_SCHEDULED, now, null, null);
                }
            }
        }
        if (activated > 0 || closed > 0) {
            log.info("Election cycle scheduled transitions: activated={} closed={}", activated, closed);
        }
        return new ClosureSummary(activated, closed);
    }

    private void deleteFilesAfterCommit(List<String> photoRefs) {
        if (photoRefs.isEmpty()) {
            return;
        }
        Runnable delete = () -> {
            int deleted = 0;
            for (String ref : photoRefs) {
                if (uploads.deleteByRef(ref)) {
                    deleted++;
                }
            }
            log.warn("Force-close upload cleanup: {} of {} candidate photo(s) deleted", deleted, photoRefs.size());
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    delete.run();
                }
            });
        } else {
            delete.run();
        }
    }
}

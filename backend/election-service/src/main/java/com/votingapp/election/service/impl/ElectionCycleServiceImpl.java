package com.votingapp.election.service.impl;

import com.votingapp.election.entity.ElectionCycle;
import com.votingapp.election.enums.ElectionStatus;
import com.votingapp.election.repository.ElectionCycleRepository;
import com.votingapp.election.service.ElectionCycleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ElectionCycleServiceImpl implements ElectionCycleService {

    private static final Logger log = LoggerFactory.getLogger(ElectionCycleServiceImpl.class);

    private final ElectionCycleRepository repository;
    private final Clock clock;

    public ElectionCycleServiceImpl(ElectionCycleRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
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
    public List<ElectionCycle> list(ElectionStatus status) {
        if (status == null) {
            return repository.findAll();
        }
        return repository.findByStatus(status);
    }

    @Override
    @Transactional
    public ElectionCycle forceClose(UUID cycleId, UUID closerId, String reason) {
        ElectionCycle cycle = repository.findById(cycleId)
                .orElseThrow(() -> new IllegalArgumentException("Election cycle not found"));
        Instant now = Instant.now(clock);
        cycle.forceClose(closerId, reason, now);
        ElectionCycle saved = repository.saveAndFlush(cycle);
        log.warn("Election cycle force-closed: id={} by={} reason={}",
                cycleId, closerId, reason);
        return saved;
    }

    @Override
    @Transactional
    public ClosureSummary runScheduledTransitions() {
        Instant now = Instant.now(clock);
        int activated = repository.activateScheduledElections(now);
        int closed = repository.closeDueActiveElections(now);
        if (activated > 0 || closed > 0) {
            log.info("Election cycle scheduled transitions: activated={} closed={}", activated, closed);
        }
        return new ClosureSummary(activated, closed);
    }
}
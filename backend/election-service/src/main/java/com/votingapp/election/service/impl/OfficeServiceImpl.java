package com.votingapp.election.service.impl;

import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;
import com.votingapp.election.entity.ElectionCycle;
import com.votingapp.election.entity.Office;
import com.votingapp.election.repository.ElectionCycleRepository;
import com.votingapp.election.repository.OfficeRepository;
import com.votingapp.election.service.OfficeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class OfficeServiceImpl implements OfficeService {

    private static final Logger log = LoggerFactory.getLogger(OfficeServiceImpl.class);

    private final OfficeRepository offices;
    private final ElectionCycleRepository cycles;
    private final Clock clock;

    public OfficeServiceImpl(OfficeRepository offices,
                             ElectionCycleRepository cycles,
                             Clock clock) {
        this.offices = offices;
        this.cycles = cycles;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Office createOffice(UUID electionCycleId,
                               OfficeType type,
                               JurisdictionLevel jurisdictionLevel,
                               String jurisdictionValue) {
        ElectionCycle cycle = cycles.findById(electionCycleId)
                .orElseThrow(() -> new IllegalArgumentException("Election cycle not found"));

        if (offices.existsByElectionCycle_IdAndTypeAndJurisdictionValue(
                electionCycleId, type, jurisdictionValue)) {
            throw new IllegalStateException(
                    "An office of type " + type + " already exists for this jurisdiction "
                            + "in the election cycle");
        }

        Instant now = Instant.now(clock);
        Office office = new Office(cycle, type, jurisdictionLevel, jurisdictionValue, now);
        Office saved = offices.saveAndFlush(office);
        log.info("Office created: id={} type={} level={} value={}",
                saved.getId(), type, jurisdictionLevel, jurisdictionValue);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Office findById(UUID id) {
        return offices.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Office not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Office> listByElectionCycle(UUID electionCycleId) {
        return offices.findByElectionCycle_Id(electionCycleId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Office> listByJurisdiction(JurisdictionLevel level, String jurisdictionValue) {
        return offices.findByJurisdictionLevelAndJurisdictionValue(level, jurisdictionValue);
    }
}
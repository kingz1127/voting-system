package com.votingapp.tally.service.impl;

import com.votingapp.tally.dto.TallyChainExportResponse;
import com.votingapp.tally.entity.TallyEntry;
import com.votingapp.tally.repository.TallyEntryRepository;
import com.votingapp.tally.service.HashChainExportService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class HashChainExportServiceImpl implements HashChainExportService {

    private final TallyEntryRepository repository;
    private final Clock clock;

    public HashChainExportServiceImpl(TallyEntryRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public TallyChainExportResponse exportChain(UUID electionCycleId, UUID officeId) {
        List<TallyEntry> chain = repository.findChainByElectionAndOffice(electionCycleId, officeId);
        List<TallyChainExportResponse.ChainEntry> entries = chain.stream()
                .map(e -> new TallyChainExportResponse.ChainEntry(
                        e.getSequenceNumber(),
                        e.getCandidateId(),
                        e.getAggregateCount(),
                        e.getPreviousHash(),
                        e.getCurrentHash(),
                        e.getUpdatedAt()))
                .toList();
        return new TallyChainExportResponse(
                electionCycleId, officeId, entries, Instant.now(clock));
    }
}
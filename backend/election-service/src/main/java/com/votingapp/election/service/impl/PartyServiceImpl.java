package com.votingapp.election.service.impl;

import com.votingapp.election.entity.Party;
import com.votingapp.election.repository.PartyRepository;
import com.votingapp.election.service.PartyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class PartyServiceImpl implements PartyService {

    private static final Logger log = LoggerFactory.getLogger(PartyServiceImpl.class);

    private final PartyRepository repository;
    private final Clock clock;

    public PartyServiceImpl(PartyRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Party createParty(String name, String abbreviation, String logoRef) {
        String trimmedName = name == null ? null : name.trim();
        String trimmedAbbr = abbreviation == null ? null : abbreviation.trim();
        if (repository.existsByName(trimmedName)) {
            throw new IllegalStateException("Party name already exists");
        }
        if (repository.existsByAbbreviation(trimmedAbbr)) {
            throw new IllegalStateException("Party abbreviation already exists");
        }
        Instant now = Instant.now(clock);
        Party saved = repository.saveAndFlush(new Party(trimmedName, trimmedAbbr, logoRef, now));
        log.info("Party created: id={} name={} abbreviation={}",
                saved.getId(), trimmedName, trimmedAbbr);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Party findById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Party not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Party> listAll() {
        return repository.findAll();
    }
}
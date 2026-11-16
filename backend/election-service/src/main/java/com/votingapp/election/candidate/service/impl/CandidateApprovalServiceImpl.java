package com.votingapp.election.candidate.service.impl;

import com.votingapp.election.candidate.entity.Candidate;
//import com.votingapp.candidate.repository.CandidateRepository;
//import com.votingapp.candidate.service.CandidateApprovalService;
import com.votingapp.election.candidate.repository.CandidateRepository;
import com.votingapp.election.candidate.service.CandidateApprovalService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class CandidateApprovalServiceImpl implements CandidateApprovalService {

    private static final Logger log = LoggerFactory.getLogger(CandidateApprovalServiceImpl.class);

    private final CandidateRepository repository;
    private final Clock clock;

    public CandidateApprovalServiceImpl(CandidateRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Candidate approve(UUID candidateId, UUID approverId) {
        Candidate candidate = repository.findById(candidateId)
                .orElseThrow(() -> new IllegalArgumentException("Candidate not found"));
        Instant now = Instant.now(clock);
        candidate.approve(approverId, now);
        Candidate saved = repository.saveAndFlush(candidate);
        log.info("Candidate approved: id={} by={}", candidateId, approverId);
        return saved;
    }

    @Override
    @Transactional
    public Candidate reject(UUID candidateId, UUID approverId, String reason) {
        Candidate candidate = repository.findById(candidateId)
                .orElseThrow(() -> new IllegalArgumentException("Candidate not found"));
        Instant now = Instant.now(clock);
        candidate.reject(approverId, reason, now);
        Candidate saved = repository.saveAndFlush(candidate);
        log.info("Candidate rejected: id={} by={} reason={}", candidateId, approverId, reason);
        return saved;
    }
}
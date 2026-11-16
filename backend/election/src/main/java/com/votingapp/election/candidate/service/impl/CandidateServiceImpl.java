package com.votingapp.election.candidate.service.impl;//package com.votingapp.candidate.service.impl;
//
//import com.votingapp.candidate.client.AuthServiceClient;
//import com.votingapp.candidate.entity.Candidate;
//import com.votingapp.candidate.enums.com.votingapp.election.candidate.enums.CandidateStatus;
//import com.votingapp.candidate.repository.CandidateRepository;
//import com.votingapp.candidate.service.CandidateService;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//
//import java.time.Clock;
//import java.time.Instant;
//import java.util.List;
//import java.util.UUID;
//
//@Service
//public class CandidateServiceImpl implements CandidateService {
//
//    private static final Logger log = LoggerFactory.getLogger(CandidateServiceImpl.class);
//
//    private final CandidateRepository repository;
//    private final AuthServiceClient authServiceClient;
//    private final Clock clock;
//
//    public CandidateServiceImpl(CandidateRepository repository,
//                                AuthServiceClient authServiceClient,
//                                Clock clock) {
//        this.repository = repository;
//        this.authServiceClient = authServiceClient;
//        this.clock = clock;
//    }
//
//    @Override
//    @Transactional
//    public Candidate register(String name,
//                              UUID partyId,
//                              UUID officeId,
//                              UUID electionCycleId,
//                              String jurisdictionValue,
//                              String photoRef,
//                              String manifesto,
//                              UUID adminId) {
//        if (adminId == null) {
//            throw new IllegalArgumentException("adminId is required");
//        }
//
//        // Verify the admin is scoped to the office. Fail-closed: if the
//        // auth-service call fails, hasOfficeScope returns false and we deny.
//        if (!authServiceClient.hasOfficeScope(adminId, officeId)) {
//            throw new IllegalStateException(
//                    "You do not have scope over this office and cannot register candidates for it");
//        }
//
//        // Application-level duplicate check. The database has a unique index
//        // too, but we want a clean 409 before hitting the constraint.
//        if (repository.existsByElectionCycleIdAndOfficeIdAndPartyIdAndNameIgnoreCase(
//                electionCycleId, officeId, partyId, name)) {
//            throw new IllegalStateException(
//                    "A candidate with this name already exists for this party and office in this cycle");
//        }
//
//        Instant now = Instant.now(clock);
//        Candidate candidate = new Candidate(
//                name, partyId, officeId, electionCycleId,
//                jurisdictionValue, photoRef, manifesto, adminId, now);
//        Candidate saved = repository.saveAndFlush(candidate);
//        log.info("Candidate registered: id={} name={} office={} byAdmin={}",
//                saved.getId(), name, officeId, adminId);
//        return saved;
//    }
//
//    @Override
//    @Transactional(readOnly = true)
//    public Candidate findById(UUID id) {
//        return repository.findById(id)
//                .orElseThrow(() -> new IllegalArgumentException("Candidate not found"));
//    }
//
//    @Override
//    @Transactional(readOnly = true)
//    public List<Candidate> listByOffice(UUID officeId) {
//        return repository.findByOfficeId(officeId);
//    }
//
//    @Override
//    @Transactional(readOnly = true)
//    public List<Candidate> listApprovedByOffice(UUID officeId) {
//        return repository.findByOfficeIdAndStatus(officeId, com.votingapp.election.candidate.enums.CandidateStatus.APPROVED);
//    }
//
//    @Override
//    @Transactional(readOnly = true)
//    public List<Candidate> listByElectionCycle(UUID electionCycleId) {
//        return repository.findByElectionCycleId(electionCycleId);
//    }
//
//    @Override
//    @Transactional(readOnly = true)
//    public List<Candidate> listByStatus(com.votingapp.election.candidate.enums.CandidateStatus status) {
//        if (status == null) {
//            return repository.findAll();
//        }
//        return repository.findByStatus(status);
//    }
//}


import com.votingapp.election.candidate.client.AuthServiceClient;
import com.votingapp.election.candidate.entity.Candidate;
//import com.votingapp.candidate.repository.CandidateRepository;
//import com.votingapp.candidate.service.CandidateService;
import com.votingapp.election.candidate.enums.CandidateStatus;
import com.votingapp.election.candidate.repository.CandidateRepository;
import com.votingapp.election.candidate.service.CandidateService;
import com.votingapp.election.enums.ElectionStatus;
import com.votingapp.election.repository.ElectionCycleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CandidateServiceImpl implements CandidateService {

    private static final Logger log = LoggerFactory.getLogger(CandidateServiceImpl.class);

    private final CandidateRepository repository;
    private final AuthServiceClient authServiceClient;
    private final Clock clock;
    private final ElectionCycleRepository cycles;

    public CandidateServiceImpl(CandidateRepository repository,
                                AuthServiceClient authServiceClient,
                                Clock clock,
                                ElectionCycleRepository cycles) {
        this.repository = repository;
        this.authServiceClient = authServiceClient;
        this.clock = clock;
        this.cycles = cycles;
    }

    @Override
    @Transactional
    public Candidate register(String name,
                              UUID partyId,
                              UUID officeId,
                              UUID electionCycleId,
                              String jurisdictionValue,
                              String photoRef,
                              String manifesto,
                              UUID adminId) {
        if (adminId == null) {
            throw new IllegalArgumentException("adminId is required");
        }

        // A closed cycle (including a force-closed and wiped one) accepts no new candidates.
        var cycle = cycles.findById(electionCycleId)
                .orElseThrow(() -> new IllegalArgumentException("Election cycle not found"));
        if (cycle.getStatus() == ElectionStatus.CLOSED) {
            throw new IllegalStateException("Election is closed; candidates cannot be registered");
        }

        if (!authServiceClient.hasOfficeScope(adminId, officeId)) {
            throw new IllegalStateException(
                    "You do not have scope over this office and cannot register candidates for it");
        }

        if (repository.existsByElectionCycleIdAndOfficeIdAndPartyIdAndNameIgnoreCaseAndStatusNot(
                electionCycleId, officeId, partyId, name, CandidateStatus.REJECTED)) {
            throw new IllegalStateException(
                    "A candidate with this name already exists for this party and office in this cycle");
        }

        Instant now = Instant.now(clock);
        Candidate candidate = new Candidate(
                name, partyId, officeId, electionCycleId,
                jurisdictionValue, photoRef, manifesto, adminId, now);
        Candidate saved = repository.saveAndFlush(candidate);
        log.info("Candidate registered: id={} name={} office={} byAdmin={}",
                saved.getId(), name, officeId, adminId);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Candidate findById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Candidate not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Candidate> listByOffice(UUID officeId) {
        return repository.findByOfficeId(officeId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Candidate> listApprovedByOffice(UUID officeId) {
        return repository.findByOfficeIdAndStatus(officeId, CandidateStatus.APPROVED);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Candidate> listByOfficeAndStatus(UUID officeId, CandidateStatus status) {
        return repository.findByOfficeIdAndStatus(officeId, status);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Candidate> listByElectionCycle(UUID electionCycleId) {
        return repository.findByElectionCycleId(electionCycleId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Candidate> listByStatus(CandidateStatus status) {
        if (status == null) {
            return repository.findAll();
        }
        return repository.findByStatus(status);
    }
}
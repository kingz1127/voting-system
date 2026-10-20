package com.votingapp.voter.service.impl;

import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.VerificationReviewService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class VerificationReviewServiceImpl implements VerificationReviewService {

    private static final Logger log = LoggerFactory.getLogger(VerificationReviewServiceImpl.class);

    private final VoterProfileRepository repository;
    private final Clock clock;

    public VerificationReviewServiceImpl(VoterProfileRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VoterProfile> listPending(Pageable pageable) {
        return repository.findByVerificationStatusOrderByCreatedAtAsc(
                VerificationStatus.PENDING_VERIFICATION, pageable);
    }

    @Override
    @Transactional
    public VoterProfile approve(UUID profileId, UUID adminId) {
        VoterProfile profile = load(profileId);
        Instant now = Instant.now(clock);
        profile.approve(adminId, now);
        VoterProfile saved = repository.saveAndFlush(profile);
        log.info("Voter approved: id={} adminId={}", profileId, adminId);

        // NOTE (Batch 6 will add): publish VoterVerifiedEvent to Kafka here.
        // See decision D8 — Kafka is deferred to Batch 6. Until then, this
        // method is the sole point at which approval happens, and the durable
        // record is the voter_profile row. Any downstream consumer that needs
        // to know about approved voters (auth-service issuing credentials,
        // audit-service writing an audit row) must currently query this
        // service's database or wait for the Kafka producer.

        return saved;
    }

    @Override
    @Transactional
    public VoterProfile reject(UUID profileId, UUID adminId, String reason) {
        VoterProfile profile = load(profileId);
        Instant now = Instant.now(clock);
        profile.reject(adminId, reason, now);
        VoterProfile saved = repository.saveAndFlush(profile);
        log.info("Voter rejected: id={} adminId={} reason={}", profileId, adminId, reason);

        // NOTE (Batch 6 will add): same as approve — VoterVerifiedEvent for rejections.
        return saved;
    }

    private VoterProfile load(UUID profileId) {
        if (profileId == null) {
            throw new IllegalArgumentException("profileId is required");
        }
        return repository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("Voter profile not found"));
    }
}
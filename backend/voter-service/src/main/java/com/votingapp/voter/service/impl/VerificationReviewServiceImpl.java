package com.votingapp.voter.service.impl;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.NotificationRequestedEvent;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.VerificationReviewService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

@Service
public class VerificationReviewServiceImpl implements VerificationReviewService {

    private static final Logger log = LoggerFactory.getLogger(VerificationReviewServiceImpl.class);
    private static final char[] ALPHANUM = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();

    private final VoterProfileRepository repository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public VerificationReviewServiceImpl(VoterProfileRepository repository,
                                         KafkaTemplate<String, Object> kafkaTemplate,
                                         Clock clock) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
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

        // 1. Generate unique official Voter ID: VTR-YEAR-8CHARS
        String voterId = generateVoterId(LocalDate.now(clock).getYear());

        // 2. Set Status = APPROVED and assign the permanent Voter ID
        profile.approve(adminId, voterId, now);
        VoterProfile saved = repository.saveAndFlush(profile);
        log.info("Voter approved: profileId={} assignedVoterId={} adminId={}", profileId, voterId, adminId);

        // 3. Dispatch Notification Event so notification-service sends email ONLY now
        publishVoterIdIssuedNotification(saved, now);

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
        return saved;
    }

    private void publishVoterIdIssuedNotification(VoterProfile voter, Instant now) {
        // The voter notification is keyed by userId, delivered to their account identifier
        NotificationRequestedEvent event = new NotificationRequestedEvent(
                UUID.randomUUID(),
                voter.getUserId().toString(), // notification consumer or gateway resolves recipient email
                "VOTER_ID_ISSUED",
                "EMAIL",
                Map.of(
                        "fullName", voter.getFullName(),
                        "voterId", voter.getVoterId()
                ),
                now
        );

        try {
            kafkaTemplate.send(KafkaTopics.NOTIFICATION_REQUESTED, voter.getId().toString(), event);
            log.info("VOTER_ID_ISSUED notification published to Kafka for voterId={}", voter.getVoterId());
        } catch (Exception e) {
            log.error("Failed to publish VOTER_ID_ISSUED for voterId={}: {}", voter.getVoterId(), e.getMessage());
        }
    }

    private String generateVoterId(int year) {
        StringBuilder sb = new StringBuilder("VTR-").append(year).append("-");
        for (int i = 0; i < 8; i++) {
            sb.append(ALPHANUM[secureRandom.nextInt(ALPHANUM.length)]);
        }
        return sb.toString();
    }

    private VoterProfile load(UUID profileId) {
        if (profileId == null) {
            throw new IllegalArgumentException("profileId is required");
        }
        return repository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("Voter profile not found"));
    }
}
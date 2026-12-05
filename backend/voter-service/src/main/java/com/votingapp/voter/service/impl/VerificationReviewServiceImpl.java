package com.votingapp.voter.service.impl;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.NotificationRequestedEvent;
import com.votingapp.voter.config.IdentityServiceProperties;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.selfie.SelfieStorageService;
import com.votingapp.voter.service.VerificationReviewService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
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
    private final WebClient webClient;
    private final IdentityServiceProperties identityProps;
    private final SelfieStorageService selfieStorage;
    private final SecureRandom secureRandom = new SecureRandom();

    public VerificationReviewServiceImpl(VoterProfileRepository repository,
                                         KafkaTemplate<String, Object> kafkaTemplate,
                                         Clock clock,
                                         WebClient.Builder webClientBuilder,
                                         IdentityServiceProperties identityProps,
                                         SelfieStorageService selfieStorage) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
        this.webClient = webClientBuilder.build();
        this.identityProps = identityProps;
        this.selfieStorage = selfieStorage;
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

        // ── Anti-manipulation guard ──
        // An admin MUST NOT approve a voter that has been flagged as a duplicate
        // or manipulation suspect (e.g. same name across states, suspicious selfie,
        // or identity-tampering indicators). Such profiles must be rejected or
        // escalated, never approved.
        if (profile.isDuplicateSuspect()) {
            throw new IllegalStateException(
                "Cannot approve voter profile " + profileId + ": it is flagged as a " +
                "duplicate/manipulation suspect (riskScore=" + profile.getDuplicateRiskScore() +
                "). Reason: " + (profile.getDuplicateReason() != null ? profile.getDuplicateReason() : "unspecified") +
                ". Reject or escalate this application instead."
            );
        }

        String voterId = generateVoterId(LocalDate.now(clock).getYear());
        profile.approve(adminId, voterId, now);
        VoterProfile saved = repository.saveAndFlush(profile);
        log.info("Voter approved: profileId={} assignedVoterId={} adminId={}", profileId, voterId, adminId);

        // Sync the new Voter ID to auth-service so citizen can log in with it
        try {
            webClient.post()
                    .uri(identityProps.baseUrl() + "/internal/assign-voter-id?appIdentityNumber="
                            + saved.getAppIdentityNumber() + "&voterId=" + voterId)
                    .header("X-Service-Token", identityProps.serviceToken())
                    .retrieve()
                    .toBodilessEntity()
                    .block(Duration.ofSeconds(5));
            log.info("Synced voterId={} to auth-service for AIN={}", voterId, saved.getAppIdentityNumber());
        } catch (Exception e) {
            log.warn("Failed to sync voter ID to auth-service: {}", e.getMessage());
        }

        publishVoterIdIssuedNotification(saved, now);
        return saved;
    }

    @Override
    @Transactional
    public VoterProfile reject(UUID profileId, UUID adminId, String reason) {
        VoterProfile profile = load(profileId);
        Instant now = Instant.now(clock);
        profile.reject(adminId, reason, now);
        // Biometric data is deleted when an application is rejected. If storage is down the
        // rejection still goes through and the path is kept so the delete can be retried.
        if (profile.getSelfiePath() != null) {
            try {
                selfieStorage.delete(profile.getSelfiePath());
                profile.setSelfiePath(null);
            } catch (RuntimeException e) {
                log.warn("Could not delete selfie for rejected profileId={}: {}", profileId, e.getMessage());
            }
        }
        VoterProfile saved = repository.saveAndFlush(profile);
        log.info("Voter rejected: id={} adminId={} reason={}", profileId, adminId, reason);
        return saved;
    }

    private void publishVoterIdIssuedNotification(VoterProfile voter, Instant now) {
        String recipientEmail = (voter.getEmail() != null && !voter.getEmail().isBlank())
                ? voter.getEmail()
                : voter.getUserId().toString();

        NotificationRequestedEvent event = new NotificationRequestedEvent(
                UUID.randomUUID(),
                recipientEmail,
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
            log.info("VOTER_ID_ISSUED notification published to Kafka for voterId={} recipient={}", voter.getVoterId(), recipientEmail);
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
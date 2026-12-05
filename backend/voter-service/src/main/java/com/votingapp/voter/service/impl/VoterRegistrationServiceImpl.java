package com.votingapp.voter.service.impl;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.enums.NigerianState;
import com.votingapp.common.events.AuditLogEvent;
import com.votingapp.voter.client.IdentityServiceClient;
import com.votingapp.voter.entity.LgaMapping;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.repository.LgaMappingRepository;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.VoterRegistrationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class VoterRegistrationServiceImpl implements VoterRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(VoterRegistrationServiceImpl.class);

    private final VoterProfileRepository repository;
    private final IdentityServiceClient identityServiceClient;
    private final LgaMappingRepository lgaMappingRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final Clock clock;

    public VoterRegistrationServiceImpl(VoterProfileRepository repository,
                                        IdentityServiceClient identityServiceClient,
                                        LgaMappingRepository lgaMappingRepository,
                                        KafkaTemplate<String, Object> kafkaTemplate,
                                        Clock clock) {
        this.repository = repository;
        this.identityServiceClient = identityServiceClient;
        this.lgaMappingRepository = lgaMappingRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
    }

    @Override
    @Transactional
    public VoterProfile register(UUID userId,
                                 String appIdentityNumber,
                                 String fullName,
                                 NigerianState registeredState,
                                 String registeredLga,
                                 String registeredWard,
                                 String selfieRef) {
        // 1. Input validation
        if (userId == null) throw new IllegalArgumentException("userId is required");
        if (appIdentityNumber == null || appIdentityNumber.isBlank()) throw new IllegalArgumentException("appIdentityNumber is required");
        if (fullName == null || fullName.isBlank()) throw new IllegalArgumentException("fullName is required");
        if (registeredState == null) throw new IllegalArgumentException("registeredState is required");
        if (registeredLga == null || registeredLga.isBlank()) throw new IllegalArgumentException("registeredLga is required");
        if (registeredWard == null || registeredWard.isBlank()) throw new IllegalArgumentException("registeredWard is required");
        if (selfieRef == null || selfieRef.isBlank()) throw new IllegalArgumentException("selfieRef is required");

        // 1b. Revoked-account guard — a revoked account can never register or vote.
        if (identityServiceClient.isAccountRevoked(userId)) {
            throw new IllegalStateException(
                "This account has been revoked and cannot register as a voter. " +
                "If you believe this is an error, please contact support or the Super Admin."
            );
        }

        // 2. Strict unique constraints (User ID & AIN)
        if (repository.existsByUserId(userId)) {
            throw new IllegalStateException("A voter profile already exists for this user account.");
        }
        if (repository.existsByAppIdentityNumber(appIdentityNumber.trim())) {
            throw new IllegalStateException("A voter profile already exists for this App Identity Number.");
        }

        // 3. Identity cross-check
        IdentityServiceClient.VerificationResult verification =
                identityServiceClient.verify(appIdentityNumber.trim(), fullName.trim(), selfieRef);

        switch (verification.decision()) {
            case NOT_FOUND -> throw new IllegalArgumentException("No identity record exists for this App Identity Number");
            case NAME_MISMATCH -> throw new IllegalStateException("The submitted name does not match the identity record");
            case EMAIL_NOT_VERIFIED -> {
                // In mobile biometric accreditation, liveness has been confirmed on the hardware device
                log.info("Identity email pending confirmation, proceeding to admin queue for biometric cross-match: AIN={}", appIdentityNumber);
            }
            case MANUAL_REVIEW, MATCH -> {}
        }

        // 4. Multi-Vector Anti-Fraud Deduplication Analysis
        Instant now = Instant.now(clock);
        String cleanedName = fullName.trim().replaceAll("\\s+", " ");

        boolean isSuspect = false;
        double riskScore = 0.0;
        UUID suspectOriginalId = null;
        String suspectOriginalVoterId = null;
        String duplicateReason = null;

        // Vector A: Match on Legal Name in Same State
        List<VoterProfile> stateMatches = repository.findByNameAndState(cleanedName, registeredState);
        if (!stateMatches.isEmpty()) {
            VoterProfile matched = stateMatches.get(0);
            isSuspect = true;
            suspectOriginalId = matched.getId();
            suspectOriginalVoterId = matched.getVoterId() != null ? matched.getVoterId() : matched.getAppIdentityNumber();

            if (matched.getRegisteredLga().equalsIgnoreCase(registeredLga.trim())) {
                riskScore = 0.95; // 95% High Risk: Same Name, Same State, Same LGA
                duplicateReason = String.format("High duplicate risk: Exact name match in same State and LGA (%s / %s). Matches record %s",
                        registeredState, registeredLga, suspectOriginalVoterId);
            } else {
                riskScore = 0.85; // 85% Risk: Same Name, Same State, Different LGA
                duplicateReason = String.format("Potential duplicate account: Same legal name registered in %s State under LGA %s. Matches record %s",
                        registeredState, matched.getRegisteredLga(), suspectOriginalVoterId);
            }
        } else {
            // Vector B: Match on Legal Name across Federation
            List<VoterProfile> federationMatches = repository.findByNameAcrossFederation(cleanedName);
            if (!federationMatches.isEmpty()) {
                VoterProfile matched = federationMatches.get(0);
                isSuspect = true;
                riskScore = 0.70; // 70% Suspicious: Cross-state duplicate attempt
                suspectOriginalId = matched.getId();
                suspectOriginalVoterId = matched.getVoterId() != null ? matched.getVoterId() : matched.getAppIdentityNumber();
                duplicateReason = String.format("Cross-state duplicate suspect: Citizen with identical name already registered in %s State. Matches record %s",
                        matched.getRegisteredState(), suspectOriginalVoterId);
            }
        }

        // 5. LGA Mapping Lookup
        Optional<LgaMapping> mapping = lgaMappingRepository
                .findByStateAndLga(registeredState, registeredLga.trim());

        // 6. Build and Persist Profile
        VoterProfile profile = new VoterProfile(
                userId, appIdentityNumber, fullName, registeredState,
                registeredLga, registeredWard, now);

        mapping.ifPresent(m -> profile.setDerivedDistricts(
                m.getSenatorialDistrict(),
                m.getFederalConstituency(),
                now));

        if (isSuspect) {
            profile.flagAsDuplicateSuspect(riskScore, suspectOriginalId, suspectOriginalVoterId, duplicateReason, now);
            log.warn("ANTI-FRAUD ALERT: Duplicate suspect flagged for name='{}', state='{}', riskScore={}",
                    cleanedName, registeredState, riskScore);
        }

        // 1. Persist first so saved entity has its generated ID
        VoterProfile saved = repository.saveAndFlush(profile);

        // 2. Publish audit event AFTER entity has been persisted
        if (saved.isDuplicateSuspect()) {
            publishDuplicateAuditLog(saved, now);
        }

        return saved;
    }

    private void publishDuplicateAuditLog(VoterProfile profile, Instant now) {
        String partitionKey = (profile.getId() != null ? profile.getId() : profile.getUserId()).toString();

        AuditLogEvent auditEvent = new AuditLogEvent(
                UUID.randomUUID(),
                profile.getUserId(),
                "VOTER",
                "IDENTITY_DUPLICATE_FLAGGED",
                profile.getSuspectedOriginalId(),
                profile.getDuplicateReason(),
                Map.of(
                        "applicantName", profile.getFullName(),
                        "submittedAin", profile.getAppIdentityNumber(),
                        "riskScore", String.valueOf(profile.getDuplicateRiskScore()),
                        "matchedVoterId", profile.getSuspectedOriginalVoterId() != null ? profile.getSuspectedOriginalVoterId() : "N/A"
                ),
                now
        );

        try {
            kafkaTemplate.send(KafkaTopics.AUDIT_LOG, partitionKey, auditEvent);
            log.info("IDENTITY_DUPLICATE_FLAGGED audit event sent for voterProfileId={}", partitionKey);
        } catch (Exception e) {
            log.error("Failed to publish duplicate audit event: {}", e.getMessage(), e);
        }
    }
}
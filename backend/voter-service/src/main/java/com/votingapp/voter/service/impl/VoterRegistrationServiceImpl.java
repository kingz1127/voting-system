package com.votingapp.voter.service.impl;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.VoterRegistrationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class VoterRegistrationServiceImpl implements VoterRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(VoterRegistrationServiceImpl.class);

    private final VoterProfileRepository repository;
    private final Clock clock;

    public VoterRegistrationServiceImpl(VoterProfileRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public VoterProfile register(UUID userId,
                                 String appIdentityNumber,
                                 String fullName,
                                 NigerianState registeredState,
                                 String registeredLga,
                                 String registeredWard) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        if (appIdentityNumber == null || appIdentityNumber.isBlank()) {
            throw new IllegalArgumentException("appIdentityNumber is required");
        }
        if (repository.existsByUserId(userId)) {
            throw new IllegalStateException("A voter profile already exists for this user");
        }
        if (repository.existsByAppIdentityNumber(appIdentityNumber.trim())) {
            throw new IllegalStateException(
                    "A voter profile already exists for this App Identity Number");
        }

        // NOTE (Batch 5.3 will add): identity cross-check via IdentityServiceClient.
        // Currently we trust the caller's claim to hold the AIN. Batch 5.3 adds
        // a call to identity-service to verify name+selfie against the AIN record.
        // That check is intentionally out of scope here to keep Batch 5.2
        // focused on the persistence model.

        Instant now = Instant.now(clock);
        VoterProfile profile = new VoterProfile(
                userId, appIdentityNumber, fullName, registeredState,
                registeredLga, registeredWard, now);
        VoterProfile saved = repository.saveAndFlush(profile);
        log.info("Voter registered: id={} userId={} state={} lga={} ward={}",
                saved.getId(), userId, registeredState, registeredLga, registeredWard);
        return saved;
    }
}
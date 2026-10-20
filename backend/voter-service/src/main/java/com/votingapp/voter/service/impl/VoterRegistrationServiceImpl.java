package com.votingapp.voter.service.impl;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.client.IdentityServiceClient;
import com.votingapp.voter.entity.LgaMapping;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.repository.LgaMappingRepository;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.VoterRegistrationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class VoterRegistrationServiceImpl implements VoterRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(VoterRegistrationServiceImpl.class);

    private final VoterProfileRepository repository;
    private final IdentityServiceClient identityServiceClient;
    private final LgaMappingRepository lgaMappingRepository;
    private final Clock clock;

    public VoterRegistrationServiceImpl(VoterProfileRepository repository,
                                        IdentityServiceClient identityServiceClient,
                                        LgaMappingRepository lgaMappingRepository,
                                        Clock clock) {
        this.repository = repository;
        this.identityServiceClient = identityServiceClient;
        this.lgaMappingRepository = lgaMappingRepository;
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
        // ---- Input validation (before any network call) ----
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        if (appIdentityNumber == null || appIdentityNumber.isBlank()) {
            throw new IllegalArgumentException("appIdentityNumber is required");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("fullName is required");
        }
        if (registeredState == null) {
            throw new IllegalArgumentException("registeredState is required");
        }
        if (registeredLga == null || registeredLga.isBlank()) {
            throw new IllegalArgumentException("registeredLga is required");
        }
        if (registeredWard == null || registeredWard.isBlank()) {
            throw new IllegalArgumentException("registeredWard is required");
        }
        if (selfieRef == null || selfieRef.isBlank()) {
            throw new IllegalArgumentException("selfieRef is required");
        }

        // ---- Duplicate checks (cheap, do them before the network call) ----
        if (repository.existsByUserId(userId)) {
            throw new IllegalStateException("A voter profile already exists for this user");
        }
        if (repository.existsByAppIdentityNumber(appIdentityNumber.trim())) {
            throw new IllegalStateException(
                    "A voter profile already exists for this App Identity Number");
        }

        // ---- Identity cross-check ----
        IdentityServiceClient.VerificationResult verification =
                identityServiceClient.verify(appIdentityNumber.trim(), fullName.trim(), selfieRef);

        switch (verification.decision()) {
            case NOT_FOUND -> throw new IllegalArgumentException(
                    "No identity record exists for this App Identity Number");
            case NAME_MISMATCH -> throw new IllegalStateException(
                    "The submitted name does not match the identity record");
            case MANUAL_REVIEW, MATCH -> {
                // Proceed to create the profile.
            }
        }

        // ---- LGA mapping lookup (nullable) ----
        // If the (state, lga) is not in the seed data, both fields remain
        // null and the voter is eligible for President/Governor/Chairman/
        // Councillor races only. Senate and House of Reps are omitted from
        // their ballot by ballot-service.
        Optional<LgaMapping> mapping = lgaMappingRepository
                .findByStateAndLga(registeredState, registeredLga.trim());

        // ---- Persist ----
        Instant now = Instant.now(clock);
        VoterProfile profile = new VoterProfile(
                userId, appIdentityNumber, fullName, registeredState,
                registeredLga, registeredWard, now);

        mapping.ifPresent(m -> profile.setDerivedDistricts(
                m.getSenatorialDistrict(),
                m.getFederalConstituency(),
                now));

        VoterProfile saved = repository.saveAndFlush(profile);

        log.info("Voter registered: id={} userId={} state={} lga={} ward={} " +
                        "senatorialDistrict={} federalConstituency={} identityDecision={}",
                saved.getId(), userId, registeredState, registeredLga, registeredWard,
                saved.getSenatorialDistrict(), saved.getFederalConstituency(),
                verification.decision());

        return saved;
    }
}
package com.votingapp.identity.service.impl;

import com.votingapp.identity.dto.IdentityRegistrationRequest;
import com.votingapp.identity.dto.IdentityRegistrationResponse;
import com.votingapp.identity.entity.IdentityRegistration;
import com.votingapp.identity.repository.IdentityRegistrationRepository;
import com.votingapp.identity.service.IdentityRegistrationService;
import com.votingapp.identity.util.AgeValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

@Service
public class IdentityRegistrationServiceImpl implements IdentityRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(IdentityRegistrationServiceImpl.class);

    /**
     * Crockford-style base32 alphabet: digits plus uppercase letters excluding
     * I, L, O, U to avoid visual confusion when a human reads or types the code.
     * 32 possible symbols. 10-character suffix gives 32^10 ≈ 1.1e15 values.
     */
    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final int SUFFIX_LENGTH = 10;
    private static final String PREFIX = "AIN-";
    private static final int MAX_ALLOCATION_ATTEMPTS = 5;

    private final IdentityRegistrationRepository repository;
    private final SecureRandom secureRandom;
    private final Clock clock;

    public IdentityRegistrationServiceImpl(IdentityRegistrationRepository repository,
                                           SecureRandom secureRandom,
                                           Clock clock) {
        this.repository = repository;
        this.secureRandom = secureRandom;
        this.clock = clock;
    }

    @Override
    @Transactional
    public IdentityRegistrationResponse register(IdentityRegistrationRequest request,
                                                 String correlationId) {
        LocalDate today = LocalDate.now(clock);
        if (!AgeValidator.isEligible(request.dateOfBirth(), today)) {
            throw new IllegalArgumentException("Applicant does not meet the minimum voting age");
        }

        Instant now = Instant.now(clock);

        // NOTE: duplicate detection (name + DOB + selfie) is NOT yet implemented.
        // Tracked as IDENT-DUP-01. Until then, no duplicate screening happens.
        // This is disclosed in the response contract by the absence of a
        // duplicate flag, and in docs/voting-integrity-limitations.md once
        // Batch 11 is written.

        IdentityRegistration entity = new IdentityRegistration(
                request.fullName().trim(),
                request.dateOfBirth(),
                request.stateOfOrigin(),
                request.lgaOfOrigin().trim(),
                request.stateOfResidence(),
                request.email().trim().toLowerCase(),
                request.selfieRef(),
                now
        );

        // Persist first so the row exists and the unique constraint is active,
        // then allocate the App Identity Number on the same transaction.
        // If the number collides with an existing one (vanishingly unlikely
        // with 32^10, but possible), the repository lookup fails and we retry.
        IdentityRegistration saved = repository.saveAndFlush(entity);

        String identityNumber = allocateUniqueIdentityNumber();
        saved.issueIdentityNumber(identityNumber, Instant.now(clock));
        IdentityRegistration finalEntity = repository.saveAndFlush(saved);

        log.info("Identity issued: id={} correlationId={}", finalEntity.getId(), correlationId);

        return new IdentityRegistrationResponse(
                finalEntity.getId(),
                finalEntity.getAppIdentityNumber(),
                finalEntity.getStatus().name(),
                finalEntity.getCreatedAt()
        );
    }

    private String allocateUniqueIdentityNumber() {
        for (int attempt = 1; attempt <= MAX_ALLOCATION_ATTEMPTS; attempt++) {
            String candidate = PREFIX + randomSuffix();
            if (!repository.existsByAppIdentityNumber(candidate)) {
                return candidate;
            }
            log.warn("App Identity Number collision on attempt {} — retrying", attempt);
        }
        throw new IllegalStateException(
                "Could not allocate a unique App Identity Number after "
                        + MAX_ALLOCATION_ATTEMPTS + " attempts");
    }

    private String randomSuffix() {
        StringBuilder sb = new StringBuilder(SUFFIX_LENGTH);
        for (int i = 0; i < SUFFIX_LENGTH; i++) {
            sb.append(ALPHABET[secureRandom.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }
}
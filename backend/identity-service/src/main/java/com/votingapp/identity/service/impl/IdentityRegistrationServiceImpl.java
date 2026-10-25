package com.votingapp.identity.service.impl;

import com.votingapp.identity.dto.IdentityRegistrationRequest;
import com.votingapp.identity.dto.IdentityRegistrationResponse;
import com.votingapp.identity.entity.IdentityRegistration;
import com.votingapp.identity.repository.IdentityRegistrationRepository;
import com.votingapp.identity.service.EmailVerificationService;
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
    private final EmailVerificationService  emailVerificationService;

    public IdentityRegistrationServiceImpl(IdentityRegistrationRepository repository,
                                           SecureRandom secureRandom,
                                           Clock clock, EmailVerificationService emailVerificationService) {
        this.repository = repository;
        this.secureRandom = secureRandom;
        this.clock = clock;
        this.emailVerificationService = emailVerificationService;
    }

    @Override
    @Transactional
    public IdentityRegistrationResponse register(IdentityRegistrationRequest request,
                                                 String correlationId) {
        LocalDate today = LocalDate.now(clock);
        if (!AgeValidator.isEligible(request.dateOfBirth(), today)) {
            throw new IllegalArgumentException("Applicant does not meet the minimum voting age");
        }

        // Duplicate checks (application-level; also enforced by DB constraints).
        String normalizedEmail = request.email().trim().toLowerCase();
        if (repository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException(
                    "A registration with this email already exists");
        }
        if (repository.existsByNormalizedNameAndDateOfBirth(
                request.fullName().trim(), request.dateOfBirth())) {
            throw new IllegalArgumentException(
                    "A registration with this name and date of birth already exists");
        }

        Instant now = Instant.now(clock);

        IdentityRegistration entity = new IdentityRegistration(
                request.fullName().trim(),
                request.dateOfBirth(),
                request.stateOfOrigin(),
                request.lgaOfOrigin().trim(),
                request.stateOfResidence(),
                normalizedEmail,
                request.selfieRef(),
                now
        );

        IdentityRegistration saved = repository.saveAndFlush(entity);

        String identityNumber = allocateUniqueIdentityNumber();
        saved.issueIdentityNumber(identityNumber, Instant.now(clock));
        IdentityRegistration finalEntity = repository.saveAndFlush(saved);

        // Issue the initial email verification OTP and publish the
        // notification.requested event. This is inside the same transaction
        // so that either both succeed or both roll back.
        emailVerificationService.issueInitialOtp(finalEntity, correlationId);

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
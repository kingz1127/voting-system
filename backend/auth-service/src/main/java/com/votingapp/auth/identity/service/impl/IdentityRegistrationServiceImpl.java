package com.votingapp.auth.identity.service.impl;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.identity.dto.IdentityRegistrationRequest;
import com.votingapp.auth.identity.dto.IdentityRegistrationResponse;
import com.votingapp.auth.identity.entity.IdentityRegistration;
import com.votingapp.auth.identity.repository.IdentityRegistrationRepository;
import com.votingapp.auth.identity.service.EmailVerificationService;
import com.votingapp.auth.identity.service.IdentityRegistrationService;
import com.votingapp.auth.identity.util.AgeValidator;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.common.enums.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.time.LocalDate;

@Service
public class IdentityRegistrationServiceImpl implements IdentityRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(IdentityRegistrationServiceImpl.class);
    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final String PREFIX = "AIN-";

    private final IdentityRegistrationRepository repository;
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom;
    private final Clock clock;
    private final EmailVerificationService emailVerificationService;

    public IdentityRegistrationServiceImpl(IdentityRegistrationRepository repository,
                                           UserAccountRepository userAccountRepository,
                                           PasswordEncoder passwordEncoder,
                                           SecureRandom secureRandom,
                                           Clock clock,
                                           EmailVerificationService emailVerificationService) {
        this.repository = repository;
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.secureRandom = secureRandom;
        this.clock = clock;
        this.emailVerificationService = emailVerificationService;
    }

    @Override
    @Transactional
    public IdentityRegistrationResponse register(IdentityRegistrationRequest request, String correlationId) {
        LocalDate today = LocalDate.now(clock);
        if (!AgeValidator.isEligible(request.dateOfBirth(), today)) {
            throw new IllegalArgumentException("Applicant does not meet the minimum voting age");
        }

        String normalizedEmail = request.email().trim().toLowerCase();
        if (repository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("A registration with this email already exists");
        }

        Instant now = Instant.now(clock);
        IdentityRegistration entity = new IdentityRegistration(
                request.fullName().trim(), request.dateOfBirth(), request.stateOfOrigin(),
                request.lgaOfOrigin().trim(), request.stateOfResidence(), normalizedEmail,
                request.selfieRef(), now
        );

        IdentityRegistration saved = repository.saveAndFlush(entity);

        String identityNumber = PREFIX + randomSuffix();
        saved.issueIdentityNumber(identityNumber, Instant.now(clock));
        IdentityRegistration finalEntity = repository.saveAndFlush(saved);

        // Create UserAccount with role VOTER and hashed password so the citizen can log in
        UUID userId = null;
        if (request.password() != null && !request.password().isBlank()) {
            String passwordHash = passwordEncoder.encode(request.password());
            UserAccount account = new UserAccount(
                    identityNumber, // loginId initially set to AIN
                    passwordHash,
                    UserRole.VOTER,
                    UserAccount.AccountStatus.ACTIVE,
                    identityNumber,
                    normalizedEmail,
                    true,
                    now
            );
            userId = userAccountRepository.save(account).getId();
            log.info("Created voter UserAccount for AIN={} email={}", identityNumber, normalizedEmail);
        }

        emailVerificationService.issueInitialOtp(finalEntity, correlationId);
        log.info("Identity issued: id={} AIN={}", finalEntity.getId(), identityNumber);

        return new IdentityRegistrationResponse(
                finalEntity.getId(),
                finalEntity.getAppIdentityNumber(),
                finalEntity.getStatus().name(),
                finalEntity.getCreatedAt(),
                userId
        );
    }

    private String randomSuffix() {
        StringBuilder sb = new StringBuilder(10);
        for (int i = 0; i < 10; i++) {
            sb.append(ALPHABET[secureRandom.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }
}
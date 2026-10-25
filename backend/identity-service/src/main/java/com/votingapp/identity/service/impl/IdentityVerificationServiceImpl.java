package com.votingapp.identity.service.impl;

import com.votingapp.identity.dto.IdentityVerificationRequest;
import com.votingapp.identity.dto.IdentityVerificationResponse;
import com.votingapp.identity.entity.IdentityRegistration;
import com.votingapp.identity.enums.IdentityStatus;
import com.votingapp.identity.enums.IdentityVerificationDecision;
import com.votingapp.identity.repository.IdentityRegistrationRepository;
import com.votingapp.identity.service.IdentityVerificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

@Service
public class IdentityVerificationServiceImpl implements IdentityVerificationService {

    private static final Logger log = LoggerFactory.getLogger(IdentityVerificationServiceImpl.class);

    private final IdentityRegistrationRepository repository;

    public IdentityVerificationServiceImpl(IdentityRegistrationRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public IdentityVerificationResponse verify(IdentityVerificationRequest request) {
        Optional<IdentityRegistration> found = repository
                .findByAppIdentityNumber(request.appIdentityNumber().trim());

        if (found.isEmpty()) {
            log.info("Identity verification: NOT_FOUND for AIN={}", request.appIdentityNumber());
            return new IdentityVerificationResponse(
                    IdentityVerificationDecision.NOT_FOUND,
                    false,
                    "No identity record exists for this App Identity Number");
        }

        IdentityRegistration record = found.get();

        // Hard gate: identities that have not verified their email cannot
        // proceed to voter registration. This is prompt §4's requirement that
        // "never grant voting eligibility based only on an email verification
        // event" — the inverse: no voting eligibility without email verification.
        if (record.getStatus() == IdentityStatus.PENDING_EMAIL_VERIFICATION) {
            return new IdentityVerificationResponse(
                    IdentityVerificationDecision.EMAIL_NOT_VERIFIED,
                    false,
                    "Email verification is required before identity verification");
        }

        boolean nameMatch = normalizedEquals(record.getFullName(), request.fullName());
        // ... rest unchanged

        // NOTE: facial comparison is not implemented. The selfieRef is accepted
        // but not analyzed. Real facial verification requires a third-party
        // provider (AWS Rekognition, Azure Face, or equivalent). Until then,
        // every name-matching application is routed to manual review.
        log.info("Identity verification: MANUAL_REVIEW for AIN={} (facial match not implemented)",
                request.appIdentityNumber());
        return new IdentityVerificationResponse(
                IdentityVerificationDecision.MANUAL_REVIEW,
                true,
                "Name matches. Facial verification is not implemented; route to manual review.");
    }

    /**
     * Normalized comparison: trim, collapse internal whitespace, NFD-normalize
     * to strip combining diacritics, uppercase for case-insensitivity.
     *
     * This handles the common real-world cases:
     *   "Ada Nwosu"     == "ada  nwosu"
     *   "Chinwe Okeke"  == "Chinwé Okeke"
     *   "Muhammad Ali"  == "MUHAMMAD ALI"
     *
     * It does NOT handle legitimate name variants (Ada vs Adaeze, Muhammad
     * vs Mohammed). Those require fuzzy matching or a name-equivalence
     * provider, and they are exactly why the decision is MANUAL_REVIEW and
     * not a hard rejection.
     */
    private static boolean normalizedEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return normalize(a).equals(normalize(b));
    }

    private static String normalize(String s) {
        String nfd = Normalizer.normalize(s, Normalizer.Form.NFD);
        String stripped = nfd.replaceAll("\\p{M}", "");
        return stripped.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }
}
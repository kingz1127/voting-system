package com.votingapp.auth.identity.service.impl;

import com.votingapp.auth.identity.dto.IdentityVerificationRequest;
import com.votingapp.auth.identity.dto.IdentityVerificationResponse;
import com.votingapp.auth.identity.entity.IdentityRegistration;
import com.votingapp.auth.identity.enums.IdentityStatus;
import com.votingapp.auth.identity.enums.IdentityVerificationDecision;
import com.votingapp.auth.identity.repository.IdentityRegistrationRepository;
import com.votingapp.auth.identity.service.IdentityVerificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

@Service
public class IdentityVerificationServiceImpl implements IdentityVerificationService {

    private final IdentityRegistrationRepository repository;

    public IdentityVerificationServiceImpl(IdentityRegistrationRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public IdentityVerificationResponse verify(IdentityVerificationRequest request) {
        Optional<IdentityRegistration> found = repository.findByAppIdentityNumber(request.appIdentityNumber().trim());
        if (found.isEmpty()) {
            return new IdentityVerificationResponse(IdentityVerificationDecision.NOT_FOUND, false, "No identity record exists for this App Identity Number");
        }

        IdentityRegistration record = found.get();
        if (record.getStatus() == IdentityStatus.PENDING_EMAIL_VERIFICATION) {
            return new IdentityVerificationResponse(IdentityVerificationDecision.EMAIL_NOT_VERIFIED, false, "Email verification is required before identity verification");
        }

        boolean nameMatch = normalize(record.getFullName()).equals(normalize(request.fullName()));
        if (!nameMatch) {
            return new IdentityVerificationResponse(IdentityVerificationDecision.NAME_MISMATCH, false, "The submitted name does not match the identity record");
        }

        return new IdentityVerificationResponse(IdentityVerificationDecision.MANUAL_REVIEW, true, "Name matches. Route to manual review.");
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }
}
package com.votingapp.identity.service;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.identity.dto.IdentityVerificationRequest;
import com.votingapp.identity.dto.IdentityVerificationResponse;
import com.votingapp.identity.entity.IdentityRegistration;
import com.votingapp.identity.enums.IdentityVerificationDecision;
import com.votingapp.identity.repository.IdentityRegistrationRepository;
import com.votingapp.identity.service.impl.IdentityVerificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Unit tests for IdentityVerificationServiceImpl.
 *
 * <p>PR 2 added a gate at the top of verify(): identities that have not
 * verified their email return EMAIL_NOT_VERIFIED before any name comparison.
 * These tests cover both the gate and the name-matching behaviour that runs
 * once the gate is passed.
 */
class IdentityVerificationServiceImplTest {

    private IdentityRegistrationRepository repository;
    private IdentityVerificationServiceImpl service;

    private IdentityRegistration storedRecord;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(IdentityRegistrationRepository.class);
        service = new IdentityVerificationServiceImpl(repository);

        storedRecord = new IdentityRegistration(
                "Ada Nwosu",
                LocalDate.of(1990, 5, 10),
                NigerianState.LAGOS,
                "Ikeja",
                NigerianState.LAGOS,
                "ada@example.com",
                "selfie://stored",
                Instant.now());
        storedRecord.issueIdentityNumber("AIN-ABC12345", Instant.now());
        // PR 2: mark email verified so the gate doesn't short-circuit.
        storedRecord.markEmailVerified(Instant.now());
    }

    // ─────────────────────────────────────────────────────────
    // PR 2: the email-verification gate
    // ─────────────────────────────────────────────────────────

    @Test
    void returnsEmailNotVerifiedForPendingIdentity() {
        IdentityRegistration pending = new IdentityRegistration(
                "Ada Nwosu",
                LocalDate.of(1990, 5, 10),
                NigerianState.LAGOS,
                "Ikeja",
                NigerianState.LAGOS,
                "ada@example.com",
                "selfie://stored",
                Instant.now());
        pending.issueIdentityNumber("AIN-PENDING001", Instant.now());
        // Do NOT call markEmailVerified — pending state.

        when(repository.findByAppIdentityNumber("AIN-PENDING001"))
                .thenReturn(Optional.of(pending));

        IdentityVerificationResponse resp = service.verify(
                new IdentityVerificationRequest(
                        "AIN-PENDING001", "Ada Nwosu", "selfie://fresh"));

        assertEquals(IdentityVerificationDecision.EMAIL_NOT_VERIFIED, resp.decision());
        assertFalse(resp.nameMatch());
    }

    @Test
    void returnsEmailNotVerifiedEvenIfNameIsWrong() {
        // The gate fires regardless of the submitted name.
        IdentityRegistration pending = new IdentityRegistration(
                "Ada Nwosu",
                LocalDate.of(1990, 5, 10),
                NigerianState.LAGOS,
                "Ikeja",
                NigerianState.LAGOS,
                "ada@example.com",
                "selfie://stored",
                Instant.now());
        pending.issueIdentityNumber("AIN-PENDING002", Instant.now());

        when(repository.findByAppIdentityNumber("AIN-PENDING002"))
                .thenReturn(Optional.of(pending));

        IdentityVerificationResponse resp = service.verify(
                new IdentityVerificationRequest(
                        "AIN-PENDING002", "Totally Different", "selfie://fresh"));

        assertEquals(IdentityVerificationDecision.EMAIL_NOT_VERIFIED, resp.decision());
    }

    // ─────────────────────────────────────────────────────────
    // NOT_FOUND (checked before the gate)
    // ─────────────────────────────────────────────────────────

    @Test
    void returnsNotFoundForUnknownAin() {
        when(repository.findByAppIdentityNumber("AIN-NOTEXIST"))
                .thenReturn(Optional.empty());

        IdentityVerificationResponse resp = service.verify(new IdentityVerificationRequest(
                "AIN-NOTEXIST", "Ada Nwosu", "selfie://fresh"));

        assertEquals(IdentityVerificationDecision.NOT_FOUND, resp.decision());
        assertFalse(resp.nameMatch());
    }

    // ─────────────────────────────────────────────────────────
    // Name-matching behaviour (only reached after EMAIL_VERIFIED)
    // ─────────────────────────────────────────────────────────

    @Test
    void returnsNameMismatchForDifferentName() {
        when(repository.findByAppIdentityNumber("AIN-ABC12345"))
                .thenReturn(Optional.of(storedRecord));

        IdentityVerificationResponse resp = service.verify(new IdentityVerificationRequest(
                "AIN-ABC12345", "John Doe", "selfie://fresh"));

        assertEquals(IdentityVerificationDecision.NAME_MISMATCH, resp.decision());
        assertFalse(resp.nameMatch());
    }

    @Test
    void returnsManualReviewForExactNameMatch() {
        when(repository.findByAppIdentityNumber("AIN-ABC12345"))
                .thenReturn(Optional.of(storedRecord));

        IdentityVerificationResponse resp = service.verify(new IdentityVerificationRequest(
                "AIN-ABC12345", "Ada Nwosu", "selfie://fresh"));

        assertEquals(IdentityVerificationDecision.MANUAL_REVIEW, resp.decision());
        assertTrue(resp.nameMatch());
    }

    @Test
    void nameMatchIsCaseInsensitive() {
        when(repository.findByAppIdentityNumber("AIN-ABC12345"))
                .thenReturn(Optional.of(storedRecord));

        IdentityVerificationResponse resp = service.verify(new IdentityVerificationRequest(
                "AIN-ABC12345", "ADA NWOSU", "selfie://fresh"));

        assertTrue(resp.nameMatch());
        assertEquals(IdentityVerificationDecision.MANUAL_REVIEW, resp.decision());
    }

    @Test
    void nameMatchCollapsesExtraWhitespace() {
        when(repository.findByAppIdentityNumber("AIN-ABC12345"))
                .thenReturn(Optional.of(storedRecord));

        IdentityVerificationResponse resp = service.verify(new IdentityVerificationRequest(
                "AIN-ABC12345", "  Ada   Nwosu  ", "selfie://fresh"));

        assertTrue(resp.nameMatch());
    }

    @Test
    void nameMatchStripsDiacritics() {
        IdentityRegistration accented = new IdentityRegistration(
                "Chinwé Okeke",
                LocalDate.of(1990, 5, 10),
                NigerianState.LAGOS,
                "Ikeja",
                NigerianState.LAGOS,
                "chinwe@example.com",
                "selfie://stored",
                Instant.now());
        accented.issueIdentityNumber("AIN-CEE12345", Instant.now());
        accented.markEmailVerified(Instant.now());
        when(repository.findByAppIdentityNumber("AIN-CEE12345"))
                .thenReturn(Optional.of(accented));

        IdentityVerificationResponse resp = service.verify(new IdentityVerificationRequest(
                "AIN-CEE12345", "Chinwe Okeke", "selfie://fresh"));

        assertTrue(resp.nameMatch());
    }
}
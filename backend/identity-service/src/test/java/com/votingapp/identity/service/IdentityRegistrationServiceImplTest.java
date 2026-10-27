package com.votingapp.identity.service;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.identity.dto.IdentityRegistrationRequest;
import com.votingapp.identity.dto.IdentityRegistrationResponse;
import com.votingapp.identity.entity.IdentityRegistration;
import com.votingapp.identity.repository.IdentityRegistrationRepository;
import com.votingapp.identity.service.impl.IdentityRegistrationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Unit tests for IdentityRegistrationServiceImpl.
 *
 * <p>PR 2 added a fourth constructor argument ({@link EmailVerificationService})
 * so that {@code register()} can issue the initial email-verification OTP
 * inside the same transaction as the identity row. This test mocks that
 * dependency and verifies the OTP issuance happens when it should.
 *
 * <p>PR 2 also added two duplicate-prevention checks (unique email, unique
 * normalized name + DOB). Those are verified here.
 */
class IdentityRegistrationServiceImplTest {

    private IdentityRegistrationRepository repository;
    private EmailVerificationService emailVerificationService;
    private IdentityRegistrationServiceImpl service;
    private Clock clock;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(IdentityRegistrationRepository.class);
        emailVerificationService = Mockito.mock(EmailVerificationService.class);
        clock = Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);
        service = new IdentityRegistrationServiceImpl(
                repository, new SecureRandom(), clock, emailVerificationService);

        // Duplicate checks: none by default. Individual tests override.
        when(repository.existsByEmail(anyString())).thenReturn(false);
        when(repository.existsByNormalizedNameAndDateOfBirth(anyString(), any()))
                .thenReturn(false);

        // Simulate @GeneratedValue(strategy = UUID): assign a UUID on first save.
        when(repository.saveAndFlush(any(IdentityRegistration.class)))
                .thenAnswer(invocation -> {
                    IdentityRegistration entity = invocation.getArgument(0);
                    if (entity.getId() == null) {
                        setId(entity, UUID.randomUUID());
                    }
                    return entity;
                });
        when(repository.existsByAppIdentityNumber(ArgumentMatchers.anyString()))
                .thenReturn(false);
    }

    @Test
    void registersEligibleApplicantAndIssuesNumber() {
        IdentityRegistrationRequest req = validRequest(LocalDate.of(1990, 5, 10));

        IdentityRegistrationResponse resp = service.register(req, "corr-1");

        assertNotNull(resp.id());
        assertNotNull(resp.appIdentityNumber());
        assertTrue(resp.appIdentityNumber().startsWith("AIN-"),
                "expected AIN- prefix, got: " + resp.appIdentityNumber());
        assertEquals(14, resp.appIdentityNumber().length(), "AIN- plus 10 chars = 14");
        // PR 2: new registrations are PENDING_EMAIL_VERIFICATION, not ACTIVE.
        assertEquals("PENDING_EMAIL_VERIFICATION", resp.status());

        // PR 2: initial OTP must be issued exactly once.
        Mockito.verify(emailVerificationService, Mockito.times(1))
                .issueInitialOtp(any(IdentityRegistration.class), anyString());
    }

    @Test
    void rejectsApplicantUnderEighteen() {
        IdentityRegistrationRequest req = validRequest(LocalDate.of(2010, 1, 2));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.register(req, "corr-2"));
        assertTrue(ex.getMessage().toLowerCase().contains("age"),
                "expected age-related message, got: " + ex.getMessage());

        Mockito.verify(repository, Mockito.never())
                .saveAndFlush(any(IdentityRegistration.class));
        Mockito.verify(emailVerificationService, Mockito.never())
                .issueInitialOtp(any(), anyString());
    }

    @Test
    void acceptsApplicantExactlyEighteenOnRegistrationDay() {
        IdentityRegistrationRequest req = validRequest(LocalDate.of(2009, 1, 1));
        IdentityRegistrationResponse resp = service.register(req, "corr-3");
        assertNotNull(resp.appIdentityNumber());
    }

    @Test
    void rejectsApplicantOneDayShortOfEighteen() {
        IdentityRegistrationRequest req = validRequest(LocalDate.of(2009, 1, 2));
        assertThrows(IllegalArgumentException.class,
                () -> service.register(req, "corr-4"));
    }

    @Test
    void normalisesEmailToLowercaseAndTrimsNameAndLga() {
        IdentityRegistrationRequest req = new IdentityRegistrationRequest(
                "  Ada Lovelace  ",
                LocalDate.of(1990, 5, 10),
                NigerianState.LAGOS,
                "  Ikeja  ",
                NigerianState.LAGOS,
                "ADA@Example.COM",
                "selfie://abc"
        );

        service.register(req, "corr-5");

        ArgumentCaptor<IdentityRegistration> captor =
                ArgumentCaptor.forClass(IdentityRegistration.class);
        Mockito.verify(repository, Mockito.atLeastOnce())
                .saveAndFlush(captor.capture());

        IdentityRegistration firstSaved = captor.getAllValues().get(0);
        assertEquals("Ada Lovelace", firstSaved.getFullName());
        assertEquals("Ikeja", firstSaved.getLgaOfOrigin());
        assertEquals("ada@example.com", firstSaved.getEmail());
    }

    @Test
    void issuedNumberRetriesOnCollisionThenSucceeds() {
        when(repository.existsByAppIdentityNumber(ArgumentMatchers.anyString()))
                .thenReturn(true)
                .thenReturn(false);

        IdentityRegistrationRequest req = validRequest(LocalDate.of(1990, 5, 10));
        IdentityRegistrationResponse resp = service.register(req, "corr-6");
        assertNotNull(resp.appIdentityNumber());
    }

    @Test
    void failsAfterTooManyCollisions() {
        when(repository.existsByAppIdentityNumber(ArgumentMatchers.anyString()))
                .thenReturn(true);

        IdentityRegistrationRequest req = validRequest(LocalDate.of(1990, 5, 10));
        assertThrows(IllegalStateException.class,
                () -> service.register(req, "corr-7"));
    }

    // ─────────────────────────────────────────────────────────
    // PR 2: duplicate prevention
    // ─────────────────────────────────────────────────────────

    @Test
    void rejectsDuplicateEmail() {
        when(repository.existsByEmail("test@example.com")).thenReturn(true);

        IdentityRegistrationRequest req = validRequest(LocalDate.of(1990, 5, 10));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.register(req, "corr-dup-email"));
        assertTrue(ex.getMessage().toLowerCase().contains("email"),
                "expected email-related message, got: " + ex.getMessage());

        // Duplicate rejected before persistence and before OTP issuance.
        Mockito.verify(repository, Mockito.never())
                .saveAndFlush(any(IdentityRegistration.class));
        Mockito.verify(emailVerificationService, Mockito.never())
                .issueInitialOtp(any(), anyString());
    }

    @Test
    void rejectsDuplicateNameAndDob() {
        when(repository.existsByNormalizedNameAndDateOfBirth(anyString(), any()))
                .thenReturn(true);

        IdentityRegistrationRequest req = validRequest(LocalDate.of(1990, 5, 10));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.register(req, "corr-dup-name"));
        assertTrue(ex.getMessage().toLowerCase().contains("name"),
                "expected name-related message, got: " + ex.getMessage());

        Mockito.verify(emailVerificationService, Mockito.never())
                .issueInitialOtp(any(), anyString());
    }

    private IdentityRegistrationRequest validRequest(LocalDate dob) {
        return new IdentityRegistrationRequest(
                "Test Person",
                dob,
                NigerianState.LAGOS,
                "Ikeja",
                NigerianState.LAGOS,
                "test@example.com",
                "selfie://test"
        );
    }

    private static void setId(IdentityRegistration entity, UUID id) {
        try {
            Field f = IdentityRegistration.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(entity, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
    }
}
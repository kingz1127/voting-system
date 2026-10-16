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
import static org.mockito.Mockito.when;

/**
 * Unit tests for IdentityRegistrationServiceImpl.
 *
 * Uses Mockito for the repository rather than a hand-rolled fake, because
 * JpaRepository's method surface is large and evolves between Spring Data
 * releases. Mockito only requires what we actually call.
 *
 * The identity-issuance save path is a bit awkward to mock because the
 * service calls saveAndFlush twice: once to create the row, once to set the
 * App Identity Number. We use an answer that simulates the JPA-assigned UUID
 * on the first save and returns the same instance on the second.
 */
class IdentityRegistrationServiceImplTest {

    private IdentityRegistrationRepository repository;
    private IdentityRegistrationServiceImpl service;
    private Clock clock;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(IdentityRegistrationRepository.class);
        clock = Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);
        service = new IdentityRegistrationServiceImpl(repository, new SecureRandom(), clock);

        // Simulate @GeneratedValue(strategy = UUID) by assigning a fresh UUID on
        // the first save, then returning the same instance on subsequent saves.
        when(repository.saveAndFlush(any(IdentityRegistration.class)))
                .thenAnswer(invocation -> {
                    IdentityRegistration entity = invocation.getArgument(0);
                    if (entity.getId() == null) {
                        setId(entity, UUID.randomUUID());
                    }
                    return entity;
                });
        // No collisions in tests by default. Individual tests can override.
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
        assertEquals("ACTIVE", resp.status());
    }

    @Test
    void rejectsApplicantUnderEighteen() {
        // On 2027-01-01, someone born 2010-01-02 is 16 years, 11 months, 30 days old.
        IdentityRegistrationRequest req = validRequest(LocalDate.of(2010, 1, 2));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.register(req, "corr-2"));
        assertTrue(ex.getMessage().toLowerCase().contains("age"),
                "expected age-related message, got: " + ex.getMessage());

        Mockito.verify(repository, Mockito.never())
                .saveAndFlush(any(IdentityRegistration.class));
    }

    @Test
    void acceptsApplicantExactlyEighteenOnRegistrationDay() {
        // Born 2009-01-01, today 2027-01-01: exactly 18.
        IdentityRegistrationRequest req = validRequest(LocalDate.of(2009, 1, 1));
        IdentityRegistrationResponse resp = service.register(req, "corr-3");
        assertNotNull(resp.appIdentityNumber());
    }

    @Test
    void rejectsApplicantOneDayShortOfEighteen() {
        // Born 2009-01-02, today 2027-01-01: 17 years, 364 days.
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

        IdentityRegistrationResponse resp = service.register(req, "corr-5");

        // Capture the entity passed to the first saveAndFlush and assert its fields.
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
        // Simulate one collision, then success.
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
                .thenReturn(true); // always collide

        IdentityRegistrationRequest req = validRequest(LocalDate.of(1990, 5, 10));
        assertThrows(IllegalStateException.class,
                () -> service.register(req, "corr-7"));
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

    /**
     * Sets the private id field on the entity, simulating what JPA would do.
     * Kept inside this test class; production code never does this.
     */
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
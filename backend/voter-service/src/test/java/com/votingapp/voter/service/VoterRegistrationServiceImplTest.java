package com.votingapp.voter.service;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.client.IdentityServiceClient;
import com.votingapp.voter.entity.LgaMapping;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.LgaMappingRepository;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.impl.VoterRegistrationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertNull;

class VoterRegistrationServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private VoterProfileRepository repository;
    private IdentityServiceClient identityClient;
    private LgaMappingRepository lgaMappingRepository;
    private VoterRegistrationServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(VoterProfileRepository.class);
        identityClient = Mockito.mock(IdentityServiceClient.class);
        lgaMappingRepository = Mockito.mock(LgaMappingRepository.class);
        service = new VoterRegistrationServiceImpl(
                repository, identityClient, lgaMappingRepository, CLOCK);
    }

    @Test
    void registerSetsDerivedDistrictsWhenMappingExists() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(identityClient.verify(any(), any(), any()))
                .thenReturn(new IdentityServiceClient.VerificationResult(
                        IdentityServiceClient.Decision.MANUAL_REVIEW, true, "ok"));

        // Mock the LGA mapping lookup
        LgaMapping mapping = Mockito.mock(LgaMapping.class);
        when(mapping.getSenatorialDistrict()).thenReturn("Lagos West");
        when(mapping.getFederalConstituency()).thenReturn("Ikeja");
        when(lgaMappingRepository.findByStateAndLga(NigerianState.LAGOS, "Ikeja"))
                .thenReturn(Optional.of(mapping));

        when(repository.saveAndFlush(any(VoterProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        VoterProfile profile = service.register(
                userId, "AIN-ABC", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x");

        assertEquals("Lagos West", profile.getSenatorialDistrict());
        assertEquals("Ikeja", profile.getFederalConstituency());
    }

    @Test
    void registerLeavesDistrictsNullWhenMappingMissing() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(identityClient.verify(any(), any(), any()))
                .thenReturn(new IdentityServiceClient.VerificationResult(
                        IdentityServiceClient.Decision.MANUAL_REVIEW, true, "ok"));
        when(lgaMappingRepository.findByStateAndLga(any(), any()))
                .thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(VoterProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        VoterProfile profile = service.register(
                userId, "AIN-ABC", "Ada",
                NigerianState.ABIA, "Aba North", "Ward 1", "selfie://x");

        org.junit.jupiter.api.Assertions.assertNull(profile.getSenatorialDistrict());
        org.junit.jupiter.api.Assertions.assertNull(profile.getFederalConstituency());
    }

    // ---- Input validation ----

    @Test
    void registerRejectsMissingUserId() {
        assertThrows(IllegalArgumentException.class, () -> service.register(
                null, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x"));
    }

    @Test
    void registerRejectsMissingAin() {
        assertThrows(IllegalArgumentException.class, () -> service.register(
                UUID.randomUUID(), "", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x"));
    }

    @Test
    void registerRejectsMissingSelfie() {
        assertThrows(IllegalArgumentException.class, () -> service.register(
                UUID.randomUUID(), "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", ""));
    }

    // ---- Duplicate checks ----

    @Test
    void registerRejectsDuplicateUserId() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.register(
                userId, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x"));

        // Confirm no identity call was made — cheap check should have failed first
        verify(identityClient, never()).verify(any(), any(), any());
    }

    @Test
    void registerRejectsDuplicateAin() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.register(
                userId, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x"));

        verify(identityClient, never()).verify(any(), any(), any());
    }

    // ---- Identity cross-check branches ----

    @Test
    void registerRejectsWhenIdentityNotFound() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(identityClient.verify(any(), any(), any()))
                .thenReturn(new IdentityServiceClient.VerificationResult(
                        IdentityServiceClient.Decision.NOT_FOUND, false, "not found"));

        assertThrows(IllegalArgumentException.class, () -> service.register(
                userId, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x"));

        verify(repository, never()).saveAndFlush(any(VoterProfile.class));
    }

    @Test
    void registerRejectsWhenNameMismatch() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(identityClient.verify(any(), any(), any()))
                .thenReturn(new IdentityServiceClient.VerificationResult(
                        IdentityServiceClient.Decision.NAME_MISMATCH, false, "mismatch"));

        assertThrows(IllegalStateException.class, () -> service.register(
                userId, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x"));

        verify(repository, never()).saveAndFlush(any(VoterProfile.class));
    }

    @Test
    void registerSucceedsOnManualReview() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(identityClient.verify(eq("AIN-ABCDEF"), eq("Ada"), eq("selfie://x")))
                .thenReturn(new IdentityServiceClient.VerificationResult(
                        IdentityServiceClient.Decision.MANUAL_REVIEW, true, "ok"));
        when(repository.saveAndFlush(any(VoterProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        VoterProfile profile = service.register(
                userId, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x");

        assertNotNull(profile);
        assertEquals(VerificationStatus.PENDING_VERIFICATION,
                profile.getVerificationStatus());
    }

    @Test
    void registerSucceedsOnMatch() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(identityClient.verify(any(), any(), any()))
                .thenReturn(new IdentityServiceClient.VerificationResult(
                        IdentityServiceClient.Decision.MATCH, true, "match"));
        when(repository.saveAndFlush(any(VoterProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        VoterProfile profile = service.register(
                userId, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x");

        assertNotNull(profile);
    }

    @Test
    void registerPropagatesIdentityUnavailable() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(identityClient.verify(any(), any(), any()))
                .thenThrow(new IdentityServiceClient.IdentityServiceUnavailableException(
                        "identity down", null));

        assertThrows(IdentityServiceClient.IdentityServiceUnavailableException.class,
                () -> service.register(
                        userId, "AIN-ABCDEF", "Ada",
                        NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x"));

        verify(repository, never()).saveAndFlush(any(VoterProfile.class));
    }
}
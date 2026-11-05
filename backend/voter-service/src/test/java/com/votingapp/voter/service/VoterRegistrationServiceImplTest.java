package com.votingapp.voter.service;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.enums.NigerianState;
import com.votingapp.common.events.AuditLogEvent;
import com.votingapp.voter.client.IdentityServiceClient;
import com.votingapp.voter.entity.LgaMapping;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.LgaMappingRepository;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.impl.VoterRegistrationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.kafka.core.KafkaTemplate;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VoterRegistrationServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private VoterProfileRepository repository;
    private IdentityServiceClient identityClient;
    private LgaMappingRepository lgaMappingRepository;
    private KafkaTemplate<String, Object> kafkaTemplate;
    private VoterRegistrationServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        repository = Mockito.mock(VoterProfileRepository.class);
        identityClient = Mockito.mock(IdentityServiceClient.class);
        lgaMappingRepository = Mockito.mock(LgaMappingRepository.class);
        kafkaTemplate = Mockito.mock(KafkaTemplate.class);

        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));

        service = new VoterRegistrationServiceImpl(
                repository, identityClient, lgaMappingRepository, kafkaTemplate, CLOCK);
    }

    @Test
    void registerFlagsDuplicateSuspectWhenNameMatchesInSameState() {
        UUID userId = UUID.randomUUID();
        UUID originalProfileId = UUID.randomUUID();

        VoterProfile existingMatch = new VoterProfile(
                UUID.randomUUID(), "AIN-EXISTING", "Ada Lovelace",
                NigerianState.LAGOS, "Ikeja", "Ward 1", Instant.now(CLOCK));
        setId(existingMatch, originalProfileId);

        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(identityClient.verify(any(), any(), any()))
                .thenReturn(new IdentityServiceClient.VerificationResult(
                        IdentityServiceClient.Decision.MANUAL_REVIEW, true, "ok"));
        when(lgaMappingRepository.findByStateAndLga(any(), any()))
                .thenReturn(Optional.empty());

        // Return the existing match in the same State and LGA
        when(repository.findByNameAndState(eq("Ada Lovelace"), eq(NigerianState.LAGOS)))
                .thenReturn(List.of(existingMatch));

        when(repository.saveAndFlush(any(VoterProfile.class)))
                .thenAnswer(inv -> {
                    VoterProfile p = inv.getArgument(0);
                    setId(p, UUID.randomUUID());
                    return p;
                });

        VoterProfile registered = service.register(
                userId, "AIN-NEW99", "Ada Lovelace",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x");

        // Assert fraud detection fields
        assertTrue(registered.isDuplicateSuspect(), "Applicant must be flagged as a duplicate suspect");
        assertEquals(0.95, registered.getDuplicateRiskScore());
        assertEquals(originalProfileId, registered.getSuspectedOriginalId());
        assertTrue(registered.getDuplicateReason().contains("Exact name match in same State and LGA"));

        // Assert audit event dispatch
        ArgumentCaptor<AuditLogEvent> auditCaptor = ArgumentCaptor.forClass(AuditLogEvent.class);
        verify(kafkaTemplate).send(
                eq(KafkaTopics.AUDIT_LOG),
                anyString(),
                auditCaptor.capture()
        );
        assertEquals("IDENTITY_DUPLICATE_FLAGGED", auditCaptor.getValue().actionType());
    }

    @Test
    void registerCleanVoterIsNotFlaggedAsSuspect() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(identityClient.verify(any(), any(), any()))
                .thenReturn(new IdentityServiceClient.VerificationResult(
                        IdentityServiceClient.Decision.MANUAL_REVIEW, true, "ok"));
        when(repository.findByNameAndState(anyString(), any()))
                .thenReturn(Collections.emptyList());
        when(repository.findByNameAcrossFederation(anyString()))
                .thenReturn(Collections.emptyList());

        when(repository.saveAndFlush(any(VoterProfile.class)))
                .thenAnswer(inv -> {
                    VoterProfile p = inv.getArgument(0);
                    setId(p, UUID.randomUUID());
                    return p;
                });

        VoterProfile profile = service.register(
                userId, "AIN-CLEAN", "Unique Citizen",
                NigerianState.LAGOS, "Ikeja", "Ward 1", "selfie://x");

        assertFalse(profile.isDuplicateSuspect());
        assertEquals(0.0, profile.getDuplicateRiskScore());
        assertNull(profile.getSuspectedOriginalId());
        verify(kafkaTemplate, never()).send(eq(KafkaTopics.AUDIT_LOG), anyString(), any());
    }

    @Test
    void registerSetsDerivedDistrictsWhenMappingExists() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(identityClient.verify(any(), any(), any()))
                .thenReturn(new IdentityServiceClient.VerificationResult(
                        IdentityServiceClient.Decision.MANUAL_REVIEW, true, "ok"));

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
    void registerRejectsDuplicateUserId() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.register(
                userId, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5", "selfie://x"));

        verify(identityClient, never()).verify(any(), any(), any());
    }

    private static void setId(VoterProfile p, UUID id) {
        try {
            Field f = VoterProfile.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(p, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
    }
}
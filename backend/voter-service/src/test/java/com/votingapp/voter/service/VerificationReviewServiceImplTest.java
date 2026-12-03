package com.votingapp.voter.service;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.enums.NigerianState;
import com.votingapp.common.events.NotificationRequestedEvent;
import com.votingapp.voter.config.IdentityServiceProperties;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.selfie.SelfieStorageService;
import com.votingapp.voter.service.impl.VerificationReviewServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VerificationReviewServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private VoterProfileRepository repository;
    private KafkaTemplate<String, Object> kafkaTemplate;
    private SelfieStorageService selfieStorageService;
    private VerificationReviewServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        repository = Mockito.mock(VoterProfileRepository.class);
        kafkaTemplate = Mockito.mock(KafkaTemplate.class);
        selfieStorageService = Mockito.mock(SelfieStorageService.class);

        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));

        // approve() syncs the new voter ID to auth-service over HTTP. Stub the HTTP layer so the
        // unit test never touches the network.
        WebClient.Builder noNetwork = WebClient.builder()
                .exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.OK).build()));
        IdentityServiceProperties identityProps =
                new IdentityServiceProperties("http://identity.test", Duration.ofSeconds(5), "test-token");

        service = new VerificationReviewServiceImpl(
                repository, kafkaTemplate, CLOCK, noNetwork, identityProps, selfieStorageService);
    }

    @Test
    void approveTransitionsStatusGeneratesVoterIdAndDispatchesNotification() {
        UUID id = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        VoterProfile profile = makePending();
        setId(profile, id);

        when(repository.findById(id)).thenReturn(Optional.of(profile));
        when(repository.saveAndFlush(any(VoterProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        VoterProfile approved = service.approve(id, adminId);

        // 1. Verify Status & Admin metadata
        assertEquals(VerificationStatus.APPROVED, approved.getVerificationStatus());
        assertEquals(adminId, approved.getVerifiedByAdminId());
        assertNotNull(approved.getVerifiedAt());

        // 2. Verify Voter ID was stamped
        assertNotNull(approved.getVoterId(), "Voter ID must not be null upon approval");
        assertTrue(approved.getVoterId().startsWith("VTR-2027-"),
                "Voter ID must follow format VTR-YYYY-XXXXXXXX, got: " + approved.getVoterId());

        // 3. Verify Notification Event was sent to Kafka topic notification.requested
        ArgumentCaptor<NotificationRequestedEvent> eventCaptor =
                ArgumentCaptor.forClass(NotificationRequestedEvent.class);

        verify(kafkaTemplate).send(
                eq(KafkaTopics.NOTIFICATION_REQUESTED),
                eq(id.toString()),
                eventCaptor.capture()
        );

        NotificationRequestedEvent sentEvent = eventCaptor.getValue();
        assertEquals("VOTER_ID_ISSUED", sentEvent.type());
        assertEquals("EMAIL", sentEvent.channel());
        assertEquals(approved.getVoterId(), sentEvent.templateData().get("voterId"));
        assertEquals("Test Voter", sentEvent.templateData().get("fullName"));
    }

    @Test
    void approveRejectsMissingProfile() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.approve(id, UUID.randomUUID()));

        verify(kafkaTemplate, never()).send(anyString(), anyString(), any());
    }

    @Test
    void approveOnAlreadyApprovedRejects() {
        UUID id = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        VoterProfile profile = makePending();
        profile.approve(adminId, "VTR-2027-EXISTING", Instant.now(CLOCK));
        setId(profile, id);

        when(repository.findById(id)).thenReturn(Optional.of(profile));

        assertThrows(IllegalStateException.class,
                () -> service.approve(id, adminId));

        verify(kafkaTemplate, never()).send(anyString(), anyString(), any());
    }

    @Test
    void rejectRequiresReason() {
        UUID id = UUID.randomUUID();
        VoterProfile profile = makePending();
        setId(profile, id);

        when(repository.findById(id)).thenReturn(Optional.of(profile));

        assertThrows(IllegalArgumentException.class,
                () -> service.reject(id, UUID.randomUUID(), "   "));

        verify(kafkaTemplate, never()).send(anyString(), anyString(), any());
    }

    @Test
    void rejectTransitionsStatusAndDoesNotSendVoterIdNotification() {
        UUID id = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        VoterProfile profile = makePending();
        setId(profile, id);

        when(repository.findById(id)).thenReturn(Optional.of(profile));
        when(repository.saveAndFlush(any(VoterProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        VoterProfile rejected = service.reject(id, adminId, "Cannot verify identity");

        assertEquals(VerificationStatus.REJECTED, rejected.getVerificationStatus());
        assertEquals(adminId, rejected.getVerifiedByAdminId());
        assertEquals("Cannot verify identity", rejected.getRejectionReason());

        // Rejection must NOT publish a VOTER_ID_ISSUED event
        verify(kafkaTemplate, never()).send(anyString(), anyString(), any());
    }

    private VoterProfile makePending() {
        return new VoterProfile(
                UUID.randomUUID(),
                "AIN-ABCDEF",
                "Test Voter",
                NigerianState.LAGOS,
                "Ikeja",
                "Ward 5",
                Instant.now(CLOCK));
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
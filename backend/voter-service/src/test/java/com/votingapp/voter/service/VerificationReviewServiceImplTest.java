package com.votingapp.voter.service;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.impl.VerificationReviewServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class VerificationReviewServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private VoterProfileRepository repository;
    private VerificationReviewServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(VoterProfileRepository.class);
        service = new VerificationReviewServiceImpl(repository, CLOCK);
    }

    @Test
    void approveTransitionsStatus() {
        UUID id = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        VoterProfile profile = makePending();
        setId(profile, id);

        when(repository.findById(id)).thenReturn(Optional.of(profile));
        when(repository.saveAndFlush(any(VoterProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        VoterProfile approved = service.approve(id, adminId);

        assertEquals(VerificationStatus.APPROVED, approved.getVerificationStatus());
        assertEquals(adminId, approved.getVerifiedByAdminId());
        assertNotNull(approved.getVerifiedAt());
    }

    @Test
    void approveRejectsMissingProfile() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.approve(id, UUID.randomUUID()));
    }

    @Test
    void approveOnAlreadyApprovedRejects() {
        UUID id = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        VoterProfile profile = makePending();
        profile.approve(adminId, Instant.now(CLOCK));
        setId(profile, id);

        when(repository.findById(id)).thenReturn(Optional.of(profile));

        assertThrows(IllegalStateException.class,
                () -> service.approve(id, adminId));
    }

    @Test
    void rejectRequiresReason() {
        UUID id = UUID.randomUUID();
        VoterProfile profile = makePending();
        setId(profile, id);

        when(repository.findById(id)).thenReturn(Optional.of(profile));

        assertThrows(IllegalArgumentException.class,
                () -> service.reject(id, UUID.randomUUID(), "   "));
    }

    @Test
    void rejectTransitionsStatus() {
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
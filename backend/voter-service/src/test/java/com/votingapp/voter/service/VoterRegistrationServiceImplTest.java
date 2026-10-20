package com.votingapp.voter.service;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.impl.VoterRegistrationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class VoterRegistrationServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private VoterProfileRepository repository;
    private VoterRegistrationServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(VoterProfileRepository.class);
        service = new VoterRegistrationServiceImpl(repository, CLOCK);
    }

    @Test
    void registerRejectsMissingUserId() {
        assertThrows(IllegalArgumentException.class, () -> service.register(
                null, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5"));
    }

    @Test
    void registerRejectsMissingAin() {
        assertThrows(IllegalArgumentException.class, () -> service.register(
                UUID.randomUUID(), "", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5"));
    }

    @Test
    void registerRejectsDuplicateUserId() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.register(
                userId, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5"));
    }

    @Test
    void registerRejectsDuplicateAin() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.register(
                userId, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5"));
    }

    @Test
    void registerSucceeds() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserId(userId)).thenReturn(false);
        when(repository.existsByAppIdentityNumber(anyString())).thenReturn(false);
        when(repository.saveAndFlush(any(VoterProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        VoterProfile profile = service.register(
                userId, "AIN-ABCDEF", "Ada",
                NigerianState.LAGOS, "Ikeja", "Ward 5");

        assertNotNull(profile);
        assertEquals(VerificationStatus.PENDING_VERIFICATION,
                profile.getVerificationStatus());
        assertEquals("Ada", profile.getFullName());
        assertEquals(NigerianState.LAGOS, profile.getRegisteredState());
    }
}
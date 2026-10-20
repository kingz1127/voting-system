package com.votingapp.candidate.service;

import com.votingapp.candidate.client.AuthServiceClient;
import com.votingapp.candidate.entity.Candidate;
import com.votingapp.candidate.enums.CandidateStatus;
import com.votingapp.candidate.repository.CandidateRepository;
import com.votingapp.candidate.service.impl.CandidateServiceImpl;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CandidateServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private CandidateRepository repository;
    private AuthServiceClient authClient;
    private CandidateServiceImpl service;

    private final UUID adminId = UUID.randomUUID();
    private final UUID partyId = UUID.randomUUID();
    private final UUID officeId = UUID.randomUUID();
    private final UUID cycleId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(CandidateRepository.class);
        authClient = Mockito.mock(AuthServiceClient.class);
        service = new CandidateServiceImpl(repository, authClient, CLOCK);
    }

    @Test
    void registerRejectsMissingAdminId() {
        assertThrows(IllegalArgumentException.class, () -> service.register(
                "Ada", partyId, officeId, cycleId, "NG/LA", null, "manifesto", null));
    }

    @Test
    void registerRejectsUnscopedAdmin() {
        when(authClient.hasOfficeScope(adminId, officeId)).thenReturn(false);

        assertThrows(IllegalStateException.class, () -> service.register(
                "Ada", partyId, officeId, cycleId, "NG/LA", null, "manifesto", adminId));
        verify(repository, never()).saveAndFlush(any(Candidate.class));
    }

    @Test
    void registerRejectsDuplicate() {
        when(authClient.hasOfficeScope(adminId, officeId)).thenReturn(true);
        when(repository.existsByElectionCycleIdAndOfficeIdAndPartyIdAndNameIgnoreCase(
                cycleId, officeId, partyId, "Ada")).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.register(
                "Ada", partyId, officeId, cycleId, "NG/LA", null, "manifesto", adminId));
    }

    @Test
    void registerSucceeds() {
        when(authClient.hasOfficeScope(adminId, officeId)).thenReturn(true);
        when(repository.existsByElectionCycleIdAndOfficeIdAndPartyIdAndNameIgnoreCase(
                any(), any(), any(), anyString())).thenReturn(false);
        when(repository.saveAndFlush(any(Candidate.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        Candidate c = service.register(
                "Ada", partyId, officeId, cycleId, "NG/LA", "photo://x", "manifesto", adminId);

        assertNotNull(c);
        assertEquals(CandidateStatus.PENDING, c.getStatus());
        assertEquals("Ada", c.getName());
    }

    @Test
    void findByIdRejectsUnknown() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(java.util.Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.findById(id));
    }
}
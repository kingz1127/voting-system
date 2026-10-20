package com.votingapp.candidate.service;

import com.votingapp.candidate.entity.Candidate;
import com.votingapp.candidate.enums.CandidateStatus;
import com.votingapp.candidate.repository.CandidateRepository;
import com.votingapp.candidate.service.impl.CandidateApprovalServiceImpl;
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

class CandidateApprovalServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private CandidateRepository repository;
    private CandidateApprovalServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(CandidateRepository.class);
        service = new CandidateApprovalServiceImpl(repository, CLOCK);
    }

    @Test
    void approveTransitionsToApproved() {
        UUID candidateId = UUID.randomUUID();
        UUID approverId = UUID.randomUUID();
        Candidate candidate = makeCandidate();
        setId(candidate, candidateId);

        when(repository.findById(candidateId)).thenReturn(Optional.of(candidate));
        when(repository.saveAndFlush(any(Candidate.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        Candidate approved = service.approve(candidateId, approverId);

        assertEquals(CandidateStatus.APPROVED, approved.getStatus());
        assertEquals(approverId, approved.getApprovedByAdminId());
        assertNotNull(approved.getApprovedAt());
    }

    @Test
    void approveOnApprovedRejects() {
        UUID candidateId = UUID.randomUUID();
        Candidate candidate = makeCandidate();
        candidate.approve(UUID.randomUUID(), Instant.now(CLOCK));
        setId(candidate, candidateId);

        when(repository.findById(candidateId)).thenReturn(Optional.of(candidate));

        assertThrows(IllegalStateException.class,
                () -> service.approve(candidateId, UUID.randomUUID()));
    }

    @Test
    void rejectRequiresReason() {
        UUID candidateId = UUID.randomUUID();
        Candidate candidate = makeCandidate();
        setId(candidate, candidateId);

        when(repository.findById(candidateId)).thenReturn(Optional.of(candidate));

        assertThrows(IllegalArgumentException.class,
                () -> service.reject(candidateId, UUID.randomUUID(), "   "));
    }

    @Test
    void rejectTransitionsToRejected() {
        UUID candidateId = UUID.randomUUID();
        UUID approverId = UUID.randomUUID();
        Candidate candidate = makeCandidate();
        setId(candidate, candidateId);

        when(repository.findById(candidateId)).thenReturn(Optional.of(candidate));
        when(repository.saveAndFlush(any(Candidate.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        Candidate rejected = service.reject(candidateId, approverId, "Incomplete documentation");

        assertEquals(CandidateStatus.REJECTED, rejected.getStatus());
        assertEquals(approverId, rejected.getApprovedByAdminId());
        assertEquals("Incomplete documentation", rejected.getRejectionReason());
    }

    private Candidate makeCandidate() {
        return new Candidate(
                "Test Candidate",
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "NG/LA",
                null,
                "manifesto",
                UUID.randomUUID(),
                Instant.now(CLOCK));
    }

    private static void setId(Candidate c, UUID id) {
        try {
            Field f = Candidate.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(c, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
    }
}
package com.votingapp.ballot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.ballot.client.ElectionServiceClient;
import com.votingapp.ballot.client.VoterServiceClient;
import com.votingapp.ballot.entity.Vote;
import com.votingapp.ballot.entity.VoteOutbox;
import com.votingapp.ballot.entity.VoterBallotStatus;
import com.votingapp.ballot.repository.VoteOutboxRepository;
import com.votingapp.ballot.repository.VoteRepository;
import com.votingapp.ballot.repository.VoterBallotStatusRepository;
import com.votingapp.ballot.service.EligibilityCheckService;
import com.votingapp.ballot.service.FacialVerificationService;
import com.votingapp.ballot.service.impl.EligibilityCheckServiceImpl;
import com.votingapp.ballot.service.impl.VoteCastingServiceImpl;
import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.NigerianState;
import com.votingapp.common.enums.OfficeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VoteCastingServiceTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-06-01T10:00:00Z"), ZoneOffset.UTC);

    private VoterServiceClient voterClient;
    private ElectionServiceClient electionClient;
    private FacialVerificationService facialVerification;
    private VoteEncryptionService encryption;
    private VoteRepository voteRepo;
    private VoterBallotStatusRepository statusRepo;
    private VoteOutboxRepository outboxRepo;
    private VoteCastingServiceImpl service;

    private final UUID voterId = UUID.randomUUID();
    private final UUID cycleId = UUID.randomUUID();
    private final UUID officeId = UUID.randomUUID();
    private final UUID candidateId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        voterClient = Mockito.mock(VoterServiceClient.class);
        electionClient = Mockito.mock(ElectionServiceClient.class);
        facialVerification = Mockito.mock(FacialVerificationService.class);
        encryption = Mockito.mock(VoteEncryptionService.class);
        voteRepo = Mockito.mock(VoteRepository.class);
        statusRepo = Mockito.mock(VoterBallotStatusRepository.class);
        outboxRepo = Mockito.mock(VoteOutboxRepository.class);

        service = new VoteCastingServiceImpl(
                voterClient, electionClient, new EligibilityCheckServiceImpl(),
                facialVerification, encryption, voteRepo, statusRepo, outboxRepo,
                new ObjectMapper().registerModule(new JavaTimeModule()),
                new SecureRandom(), CLOCK);

        // Facial verification passes by default in tests.
        Mockito.doNothing().when(facialVerification).verify(Mockito.anyString(), Mockito.any());
    }

    private VoterServiceClient.VoterProfileSnapshot approvedVoter() {
        return new VoterServiceClient.VoterProfileSnapshot(
                voterId, "AIN-X", NigerianState.LAGOS, "Ikeja", "Ward 5",
                "Lagos West", "Ikeja", "APPROVED");
    }

    private ElectionServiceClient.OfficeSnapshot governorOffice() {
        return new ElectionServiceClient.OfficeSnapshot(
                officeId, cycleId, OfficeType.GOVERNOR,
                JurisdictionLevel.STATE, "NG/LAGOS");
    }

    @Test
    void castRejectsMissingVoterProfile() {
        when(voterClient.getMyProfile(voterId)).thenReturn(null);
        assertThrows(IllegalArgumentException.class,
                () -> service.castVote(voterId, cycleId, officeId, candidateId, null));
    }

    @Test
    void castRejectsUnverifiedVoter() {
        var voter = new VoterServiceClient.VoterProfileSnapshot(
                voterId, "AIN-X", NigerianState.LAGOS, "Ikeja", "Ward 5",
                "Lagos West", "Ikeja", "PENDING_VERIFICATION");
        when(voterClient.getMyProfile(voterId)).thenReturn(voter);
        when(electionClient.getOfficesByElectionCycle(cycleId))
                .thenReturn(List.of(governorOffice()));

        assertThrows(VoteCastingService.NotEligibleException.class,
                () -> service.castVote(voterId, cycleId, officeId, candidateId, null));
    }

    @Test
    void castRejectsUnknownOffice() {
        when(voterClient.getMyProfile(voterId)).thenReturn(approvedVoter());
        when(electionClient.getOfficesByElectionCycle(cycleId)).thenReturn(List.of());

        assertThrows(IllegalArgumentException.class,
                () -> service.castVote(voterId, cycleId, officeId, candidateId, null));
    }

    @Test
    void castRejectsIneligibleOffice() {
        // Voter from Lagos voting for Kano governor
        when(voterClient.getMyProfile(voterId)).thenReturn(approvedVoter());
        var kanoGovernor = new ElectionServiceClient.OfficeSnapshot(
                officeId, cycleId, OfficeType.GOVERNOR,
                JurisdictionLevel.STATE, "NG/KANO");
        when(electionClient.getOfficesByElectionCycle(cycleId)).thenReturn(List.of(kanoGovernor));

        assertThrows(VoteCastingService.NotEligibleException.class,
                () -> service.castVote(voterId, cycleId, officeId, candidateId, null));
    }

    @Test
    void castRejectsAlreadyVoted() {
        when(voterClient.getMyProfile(voterId)).thenReturn(approvedVoter());
        when(electionClient.getOfficesByElectionCycle(cycleId))
                .thenReturn(List.of(governorOffice()));
        when(statusRepo.findByVoterIdAndElectionCycleIdAndOfficeId(voterId, cycleId, officeId))
                .thenReturn(Optional.of(Mockito.mock(VoterBallotStatus.class)));

        assertThrows(VoteCastingService.AlreadyVotedException.class,
                () -> service.castVote(voterId, cycleId, officeId, candidateId, null, null));
    }

    private void candidateIsOnBallot() {
        when(electionClient.getCandidatesByOffice(officeId)).thenReturn(List.of(
                new ElectionServiceClient.CandidateSnapshot(candidateId, "Candidate", null, "APPROVED")));
    }

    @Test
    void castRejectsCandidateNotOnBallot() {
        when(voterClient.getMyProfile(voterId)).thenReturn(approvedVoter());
        when(electionClient.getOfficesByElectionCycle(cycleId))
                .thenReturn(List.of(governorOffice()));
        when(statusRepo.findByVoterIdAndElectionCycleIdAndOfficeId(voterId, cycleId, officeId))
                .thenReturn(Optional.empty());
        // The office has an approved candidate, but not the one submitted.
        when(electionClient.getCandidatesByOffice(officeId)).thenReturn(List.of(
                new ElectionServiceClient.CandidateSnapshot(UUID.randomUUID(), "Other", null, "APPROVED")));

        assertThrows(IllegalArgumentException.class,
                () -> service.castVote(voterId, cycleId, officeId, candidateId, null, null));

        verify(voteRepo, never()).save(any(Vote.class));
        verify(statusRepo, never()).saveAndFlush(any(VoterBallotStatus.class));
    }

    @Test
    void castSucceedsWhenEligible() {
        when(voterClient.getMyProfile(voterId)).thenReturn(approvedVoter());
        when(electionClient.getOfficesByElectionCycle(cycleId))
                .thenReturn(List.of(governorOffice()));
        candidateIsOnBallot();
        when(statusRepo.findByVoterIdAndElectionCycleIdAndOfficeId(voterId, cycleId, officeId))
                .thenReturn(Optional.empty());
        when(encryption.encrypt(candidateId)).thenReturn("encrypted-blob");
        when(voteRepo.save(any(Vote.class))).thenAnswer(inv -> inv.getArgument(0));
        when(statusRepo.saveAndFlush(any(VoterBallotStatus.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(outboxRepo.save(any(VoteOutbox.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = service.castVote(voterId, cycleId, officeId, candidateId, null, null);

        assertNotNull(result.ballotToken());
        assertNotNull(result.castAt());
        verify(voteRepo).save(any(Vote.class));
        verify(statusRepo).saveAndFlush(any(VoterBallotStatus.class));
        verify(outboxRepo).save(any(VoteOutbox.class));
    }

    @Test
    void castDoesNotPersistWhenEligibilityFails() {
        when(voterClient.getMyProfile(voterId)).thenReturn(approvedVoter());
        when(electionClient.getOfficesByElectionCycle(cycleId))
                .thenReturn(List.of(governorOffice()));
        when(statusRepo.findByVoterIdAndElectionCycleIdAndOfficeId(voterId, cycleId, officeId))
                .thenReturn(Optional.of(Mockito.mock(VoterBallotStatus.class)));

        assertThrows(VoteCastingService.AlreadyVotedException.class,
                () -> service.castVote(voterId, cycleId, officeId, candidateId, null, null));

        verify(voteRepo, never()).save(any(Vote.class));
        verify(statusRepo, never()).saveAndFlush(any(VoterBallotStatus.class));
        verify(outboxRepo, never()).save(any(VoteOutbox.class));
    }
}
package com.votingapp.voter.service;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.impl.TurnoutAggregationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TurnoutAggregationServiceImplTest {

    private VoterProfileRepository repository;
    private TurnoutAggregationServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(VoterProfileRepository.class);
        service = new TurnoutAggregationServiceImpl(repository);
    }

    @Test
    void getStatsStateOnlyUsesStateQueries() {
        when(repository.countAllByState(NigerianState.LAGOS)).thenReturn(100L);
        when(repository.countApprovedByState(NigerianState.LAGOS)).thenReturn(80L);

        TurnoutAggregationService.TurnoutStats stats =
                service.getStats(NigerianState.LAGOS, null);

        assertEquals(100L, stats.registeredCount());
        assertEquals(80L, stats.approvedCount());
        assertEquals(0L, stats.votedCount());
        verify(repository).countAllByState(NigerianState.LAGOS);
        verify(repository).countApprovedByState(NigerianState.LAGOS);
    }

    @Test
    void getStatsStateAndLgaUsesLgaQueries() {
        when(repository.countAllByStateAndLga(NigerianState.LAGOS, "Ikeja")).thenReturn(40L);
        when(repository.countApprovedByStateAndLga(NigerianState.LAGOS, "Ikeja")).thenReturn(30L);

        TurnoutAggregationService.TurnoutStats stats =
                service.getStats(NigerianState.LAGOS, "Ikeja");

        assertEquals(40L, stats.registeredCount());
        assertEquals(30L, stats.approvedCount());
        verify(repository).countAllByStateAndLga(NigerianState.LAGOS, "Ikeja");
        verify(repository).countApprovedByStateAndLga(NigerianState.LAGOS, "Ikeja");
    }
}
package com.votingapp.tally.service;

import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TallyVisibilityGateTest {

    private final UUID cycle = UUID.randomUUID();
    private ElectionStatusCache status;
    private ElectionWipeGuard wipe;

    @BeforeEach
    void setUp() {
        status = Mockito.mock(ElectionStatusCache.class);
        wipe = Mockito.mock(ElectionWipeGuard.class);
    }

    private TallyVisibilityGate gate(boolean hide) {
        return new TallyVisibilityGate(hide, status, wipe);
    }

    @Test
    void withTheSwitchOffNothingChanges_votersSeeCountsWhileVotingIsOpen() {
        when(status.isClosed(cycle)).thenReturn(false);
        assertDoesNotThrow(() -> gate(false).requireVisible(cycle, UserRole.VOTER));
        verify(status, never()).isClosed(any());
    }

    @Test
    void withTheSwitchOnVotersAreRefusedUntilTheElectionCloses() {
        when(status.isClosed(cycle)).thenReturn(false);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> gate(true).requireVisible(cycle, UserRole.VOTER));
        assertEquals(HttpStatus.FORBIDDEN.value(), ex.getStatusCode().value());

        when(status.isClosed(cycle)).thenReturn(true);
        assertDoesNotThrow(() -> gate(true).requireVisible(cycle, UserRole.VOTER));
    }

    @Test
    void withTheSwitchOnStaffCanStillMonitorWhileVotingIsOpen() {
        when(status.isClosed(cycle)).thenReturn(false);
        assertDoesNotThrow(() -> gate(true).requireVisible(cycle, UserRole.ADMIN));
        assertDoesNotThrow(() -> gate(true).requireVisible(cycle, UserRole.SUPER_ADMIN));
    }

    @Test
    void aWipedElectionAnswersGoneForEveryoneWhateverTheSwitch() {
        when(wipe.isWiped(cycle)).thenReturn(true);
        for (boolean hide : new boolean[]{false, true}) {
            for (UserRole role : UserRole.values()) {
                ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                        () -> gate(hide).requireVisible(cycle, role));
                assertEquals(HttpStatus.GONE.value(), ex.getStatusCode().value());
            }
        }
    }
}

package com.votingapp.election.service;

import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;
import com.votingapp.election.entity.ElectionCycle;
import com.votingapp.election.entity.Office;
import com.votingapp.election.repository.ElectionCycleRepository;
import com.votingapp.election.repository.OfficeRepository;
import com.votingapp.election.service.impl.OfficeServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class OfficeServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private OfficeRepository offices;
    private ElectionCycleRepository cycles;
    private OfficeServiceImpl service;

    @BeforeEach
    void setUp() {
        offices = Mockito.mock(OfficeRepository.class);
        cycles = Mockito.mock(ElectionCycleRepository.class);
        service = new OfficeServiceImpl(offices, cycles, CLOCK);
    }

    @Test
    void createRejectsUnknownCycle() {
        UUID cycleId = UUID.randomUUID();
        when(cycles.findById(cycleId)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.createOffice(cycleId, OfficeType.PRESIDENT,
                        JurisdictionLevel.NATIONAL, "NG"));
    }

    @Test
    void createRejectsDuplicateOffice() {
        UUID cycleId = UUID.randomUUID();
        ElectionCycle cycle = makeCycle(cycleId);
        when(cycles.findById(cycleId)).thenReturn(Optional.of(cycle));
        when(offices.existsByElectionCycle_IdAndTypeAndJurisdictionValue(
                cycleId, OfficeType.PRESIDENT, "NG")).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> service.createOffice(cycleId, OfficeType.PRESIDENT,
                        JurisdictionLevel.NATIONAL, "NG"));
    }

    @Test
    void createRejectsMismatchedJurisdictionLevel() {
        UUID cycleId = UUID.randomUUID();
        ElectionCycle cycle = makeCycle(cycleId);
        when(cycles.findById(cycleId)).thenReturn(Optional.of(cycle));
        when(offices.existsByElectionCycle_IdAndTypeAndJurisdictionValue(
                any(), any(), anyString())).thenReturn(false);

        // PRESIDENT requires NATIONAL; STATE is wrong.
        assertThrows(IllegalArgumentException.class,
                () -> service.createOffice(cycleId, OfficeType.PRESIDENT,
                        JurisdictionLevel.STATE, "NG/LA"));
    }

    @Test
    void createSucceeds() {
        UUID cycleId = UUID.randomUUID();
        ElectionCycle cycle = makeCycle(cycleId);
        when(cycles.findById(cycleId)).thenReturn(Optional.of(cycle));
        when(offices.existsByElectionCycle_IdAndTypeAndJurisdictionValue(
                any(), any(), anyString())).thenReturn(false);
        when(offices.saveAndFlush(any(Office.class))).thenAnswer(inv -> inv.getArgument(0));

        Office office = service.createOffice(cycleId, OfficeType.GOVERNOR,
                JurisdictionLevel.STATE, "NG/LA");
        assertNotNull(office);
    }

    private ElectionCycle makeCycle(UUID id) {
        ElectionCycle cycle = new ElectionCycle(
                2027,
                Instant.parse("2027-06-01T00:00:00Z"),
                Instant.parse("2027-06-15T00:00:00Z"),
                Instant.now(CLOCK));
        try {
            Field f = ElectionCycle.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(cycle, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
        return cycle;
    }
}
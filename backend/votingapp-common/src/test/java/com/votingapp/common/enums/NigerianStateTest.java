package com.votingapp.common.enums;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NigerianStateTest {

    @Test
    void contains36StatesPlusFct() {
        assertEquals(37, NigerianState.values().length,
                "Expected 36 states + FCT = 37 entries");
    }

    @Test
    void hasNoDuplicates() {
        Set<NigerianState> set = new HashSet<>(Arrays.asList(NigerianState.values()));
        assertEquals(NigerianState.values().length, set.size(),
                "Duplicate enum constant detected");
    }

    @Test
    void includesFct() {
        assertEquals("FCT_ABUJA", NigerianState.FCT_ABUJA.name());
    }

    @Test
    void includesRepresentativeStates() {
        assertTrue(Arrays.asList(NigerianState.values()).contains(NigerianState.LAGOS));
        assertTrue(Arrays.asList(NigerianState.values()).contains(NigerianState.KANO));
        assertTrue(Arrays.asList(NigerianState.values()).contains(NigerianState.RIVERS));
        assertTrue(Arrays.asList(NigerianState.values()).contains(NigerianState.BORNO));
    }
}
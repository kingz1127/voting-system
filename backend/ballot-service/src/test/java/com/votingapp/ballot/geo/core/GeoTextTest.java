package com.votingapp.ballot.geo.core;

import com.votingapp.common.enums.NigerianState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoTextTest {

    @Test
    void normalizesCaseAccentsPunctuationAndLgaWords() {
        assertEquals("ikeja", GeoText.normalize("Ikeja"));
        assertEquals("ikeja", GeoText.normalize("  IKEJA LGA "));
        assertEquals("ikeja", GeoText.normalize("Ikeja Local Government Area"));
        assertEquals("ajeromiifelodun", GeoText.normalize("Ajeromi-Ifelodun"));
        assertEquals("ajeromiifelodun", GeoText.normalize("Ajeromi/Ifelodun"));
        assertEquals("ikeja", GeoText.normalize("Ikéja"));
        assertEquals("", GeoText.normalize(null));
    }

    @Test
    void mapsBoundaryStateNamesToTheEnum() {
        assertEquals(NigerianState.AKWA_IBOM, GeoText.stateFromName("Akwa Ibom").orElseThrow());
        assertEquals(NigerianState.CROSS_RIVER, GeoText.stateFromName("Cross River").orElseThrow());
        assertEquals(NigerianState.FCT_ABUJA, GeoText.stateFromName("Federal Capital Territory").orElseThrow());
        assertEquals(NigerianState.FCT_ABUJA, GeoText.stateFromName("FCT").orElseThrow());
        assertEquals(NigerianState.FCT_ABUJA, GeoText.stateFromName("Abuja").orElseThrow());
        assertEquals(NigerianState.NASARAWA, GeoText.stateFromName("Nassarawa").orElseThrow());
        assertEquals(NigerianState.LAGOS, GeoText.stateFromName("lagos").orElseThrow());
        assertTrue(GeoText.stateFromName("Atlantis").isEmpty());
        assertTrue(GeoText.stateFromName("").isEmpty());
    }

    @Test
    void everyEnumStateIsReachableFromItsOwnName() {
        for (NigerianState s : NigerianState.values()) {
            assertEquals(s, GeoText.stateFromName(s.name().replace('_', ' ')).orElseThrow(), s.name());
        }
    }

    @Test
    void parsesTheEnumNameTheVoterServiceSends() {
        assertEquals(NigerianState.FCT_ABUJA, GeoText.stateFromEnumName("fct_abuja").orElseThrow());
        assertTrue(GeoText.stateFromEnumName("FCT").isEmpty()); // not an enum value; boundary alias only
        assertTrue(GeoText.stateFromEnumName(null).isEmpty());
    }
}

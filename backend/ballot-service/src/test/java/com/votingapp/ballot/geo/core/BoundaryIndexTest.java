package com.votingapp.ballot.geo.core;

import com.votingapp.common.enums.NigerianState;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoundaryIndexTest {

    @Test
    void assignsEachLgaToTheStateThatContainsIt() throws IOException {
        BoundaryIndex idx = GeoFixtures.index();
        assertEquals(List.of("Ikeja", "Surulere"), idx.lgaNames(NigerianState.LAGOS));
        assertEquals(List.of("Fagge", "Kano Municipal"), idx.lgaNames(NigerianState.KANO));
        assertTrue(idx.lgaNames(NigerianState.FCT_ABUJA).isEmpty());
        assertTrue(idx.warnings().stream().anyMatch(w -> w.contains("3 of 37 states")));
    }

    @Test
    void looksLgasUpByNormalisedNameInsideTheRightState() throws IOException {
        BoundaryIndex idx = GeoFixtures.index();
        assertTrue(idx.lga(NigerianState.LAGOS, "IKEJA").isPresent());
        assertTrue(idx.lga(NigerianState.LAGOS, " Ikeja LGA ").isPresent());
        assertFalse(idx.lga(NigerianState.KANO, "Ikeja").isPresent(), "Ikeja is not in Kano");
        assertFalse(idx.lga(NigerianState.LAGOS, "Atlantis").isPresent());
    }

    @Test
    void pointInPolygonWithAndWithoutBuffer() throws IOException {
        BoundaryIndex idx = GeoFixtures.index();
        var ikeja = idx.lga(NigerianState.LAGOS, "Ikeja").orElseThrow();
        assertTrue(BoundaryIndex.within(ikeja, 2.5, 2.5, 0));          // lat, lng: inside
        assertFalse(BoundaryIndex.within(ikeja, 2.5, 3.5, 0));         // inside Surulere, not Ikeja
        assertTrue(BoundaryIndex.within(ikeja, 3.0009, 2.5, 300));      // ~100 m outside the north edge
        assertFalse(BoundaryIndex.within(ikeja, 3.02, 2.5, 300));       // ~2.2 km outside
    }

    @Test
    void countryOutline() throws IOException {
        BoundaryIndex idx = GeoFixtures.countryOnly();
        assertTrue(idx.hasCountry());
        assertFalse(idx.hasStates());
        assertTrue(idx.insideCountry(5, 5, 0));
        assertFalse(idx.insideCountry(20, 5, 0));
        assertTrue(idx.insideCountry(10.02, 5, 5_000)); // ~2.2 km outside, inside a 5 km buffer
    }

    @Test
    void lgaFileWithoutStatesIsIgnoredWithAWarning() throws IOException {
        String lgas = "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\",\"properties\":{\"shapeName\":\"X\"},"
                + "\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[[[0,0],[1,0],[1,1],[0,0]]]}}]}";
        BoundaryIndex idx = BoundaryIndex.load(null, null, new ByteArrayInputStream(lgas.getBytes(StandardCharsets.UTF_8)));
        assertFalse(idx.hasLgas());
        assertTrue(idx.warnings().stream().anyMatch(w -> w.contains("without a state file")));
    }

    @Test
    void rejectsGeoJsonThatIsNotAFeatureCollection() {
        var bad = new ByteArrayInputStream("{\"type\":\"Point\"}".getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> BoundaryIndex.load(bad, null, null));
    }

    @Test
    void repairsSelfIntersectingPolygons() throws IOException {
        // a "bow-tie" ring is invalid; the loader must not throw and the area must still work
        String bow = "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\",\"properties\":{\"name\":\"Nigeria\"},"
                + "\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[[[0,0],[10,10],[10,0],[0,10],[0,0]]]}}]}";
        BoundaryIndex idx = BoundaryIndex.load(new ByteArrayInputStream(bow.getBytes(StandardCharsets.UTF_8)), null, null);
        assertTrue(idx.hasCountry());
    }
}

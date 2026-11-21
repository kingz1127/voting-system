package com.votingapp.ballot.geo.core;

import com.votingapp.ballot.geo.core.GeoDecisionEngine.Code;
import com.votingapp.ballot.geo.core.GeoDecisionEngine.Decision;
import com.votingapp.ballot.geo.core.GeoDecisionEngine.Input;
import com.votingapp.ballot.geo.core.GeoDecisionEngine.Level;
import com.votingapp.ballot.geo.core.GeoDecisionEngine.Settings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoDecisionEngineTest {

    private static final Instant NOW = InputBuilder.NOW;

    private BoundaryIndex index;
    private GeoDecisionEngine engine;

    @BeforeEach
    void setUp() throws IOException {
        index = GeoFixtures.index();
        engine = new GeoDecisionEngine(Settings.defaults());
    }

    private static InputBuilder base() {
        return InputBuilder.base();
    }

    private Decision decide(Input in) {
        return engine.decide(in, NOW, index);
    }

    // ---------------------------------------------------------------- happy paths

    @Test
    void insideRegisteredLgaIsAllowedAtLgaLevel() {
        Decision d = decide(base().build());
        assertTrue(d.allowed());
        assertEquals(Code.OK, d.code());
        assertEquals(Level.LGA, d.level());
    }

    @Test
    void lgaNameIsMatchedLeniently() {
        assertEquals(Level.LGA, decide(base().lga("IKEJA local government").build()).level());
    }

    @Test
    void edgeToleranceAllowsAVoterJustOutsideTheLine() {
        // ~100 m north of Ikeja's edge, 10 m accuracy: inside 300 m + 10 m tolerance
        assertTrue(decide(base().at(3.0009, 2.5).build()).allowed());
    }

    // ---------------------------------------------------------------- fallbacks (data missing, not the voter's fault)

    @Test
    void unknownLgaFallsBackToStateLevel() {
        Decision d = decide(base().lga("Atlantis").build());
        assertTrue(d.allowed());
        assertEquals(Level.STATE, d.level());
    }

    @Test
    void stateWithoutLgaDataFallsBackToStateLevel() {
        Decision d = decide(base().state("FCT_ABUJA").lga("Garki").at(5.5, 5.5).build());
        assertTrue(d.allowed());
        assertEquals(Level.STATE, d.level());
    }

    @Test
    void unknownStateFallsBackToCountryLevel() {
        Decision d = decide(base().state(null).lga(null).at(9, 9).build());
        assertTrue(d.allowed());
        assertEquals(Level.COUNTRY, d.level());
    }

    // ---------------------------------------------------------------- wrong place

    @Test
    void insideTheStateButOutsideTheLgaIsBlocked() {
        Decision d = decide(base().at(2.5, 3.5).build()); // Surulere
        assertFalse(d.allowed());
        assertEquals(Code.OUTSIDE_LGA, d.code());
        assertFalse(d.retryable());
    }

    @Test
    void outsideTheStateWhenOnlyStateDataExistsIsBlocked() {
        Decision d = decide(base().lga("Atlantis").at(7, 7).build()); // Kano
        assertEquals(Code.OUTSIDE_STATE, d.code());
    }

    @Test
    void farOutsideTheLgaEdgeIsBlocked() {
        assertEquals(Code.OUTSIDE_LGA, decide(base().at(3.02, 2.5).build()).code()); // ~2 km
    }

    @Test
    void gpsOutsideNigeriaIsBlocked() {
        assertEquals(Code.GPS_COUNTRY, decide(base().at(20, 5).build()).code());
    }

    @Test
    void justPastTheCoarseCountryEdgeIsToleratedWhenNoStateAreaApplies() {
        Decision d = decide(base().state(null).lga(null).at(5, 10.02).build()); // ~2 km outside
        assertTrue(d.allowed());
    }

    // ---------------------------------------------------------------- VPN / network

    @Test
    void ipOutsideNigeriaIsBlocked() {
        assertEquals(Code.IP_COUNTRY, decide(base().ipCountry("GB").build()).code());
    }

    @Test
    void anonymizerIpIsBlockedEvenWhenTheCountryLooksRight() {
        assertEquals(Code.VPN_IP, decide(base().anonymizer(true).build()).code());
    }

    @Test
    void vpnReportedByThePhoneIsBlocked() {
        assertEquals(Code.VPN_DEVICE, decide(base().vpn(true).build()).code());
    }

    @Test
    void unknownIpCountryAsksTheVoterToRetry() {
        Decision d = decide(base().ipCountry(null).build());
        assertEquals(Code.IP_UNKNOWN, d.code());
        assertTrue(d.retryable());
    }

    @Test
    void ipCountryIsSkippedWhenNoIpDatabaseIsConfigured() {
        engine = new GeoDecisionEngine(new Settings("NG", 150, Duration.ofMinutes(2), Duration.ofSeconds(30), 300, 5000, false, false));
        assertTrue(decide(base().ipCountry(null).build()).allowed());
    }

    @Test
    void privateIpIsRefusedUnlessExplicitlyAllowedForDevelopment() {
        assertEquals(Code.IP_UNKNOWN, decide(base().privateIp(true).build()).code());
        engine = new GeoDecisionEngine(new Settings("NG", 150, Duration.ofMinutes(2), Duration.ofSeconds(30), 300, 5000, true, true));
        assertTrue(decide(base().privateIp(true).ipCountry(null).build()).allowed());
    }

    // ---------------------------------------------------------------- GPS quality / spoofing

    @Test
    void mockLocationIsBlocked() {
        assertEquals(Code.MOCK_LOCATION, decide(base().mock(true).build()).code());
    }

    @Test
    void missingOrInvalidFixAsksToRetry() {
        assertEquals(Code.GPS_MISSING, decide(base().noFix().build()).code());
        assertEquals(Code.GPS_MISSING, decide(base().at(95, 2.5).build()).code());
        assertTrue(decide(base().noFix().build()).retryable());
    }

    @Test
    void oldOrFutureFixesAreRejected() {
        assertEquals(Code.GPS_STALE, decide(base().capturedAt(NOW.minusSeconds(300)).build()).code());
        assertEquals(Code.GPS_STALE, decide(base().capturedAt(NOW.plusSeconds(120)).build()).code());
        assertEquals(Code.GPS_STALE, decide(base().capturedAt(null).build()).code());
        assertTrue(decide(base().capturedAt(NOW.minusSeconds(30)).build()).allowed());
    }

    @Test
    void weakAccuracyAsksToRetryRatherThanFailing() {
        Decision d = decide(base().accuracy(800.0).build());
        assertEquals(Code.GPS_WEAK, d.code());
        assertTrue(d.retryable());
    }

    @Test
    void anIndoorFixWithAWideErrorRadiusIsAcceptedWhenDeepInsideTheLga() {
        // 400 m accuracy is typical indoors / on Wi-Fi positioning; the LGA is far larger than that
        Decision d = decide(base().accuracy(400.0).at(2.5, 2.5).build());
        assertTrue(d.allowed());
        assertEquals(Level.LGA, d.level());
    }

    @Test
    void spoofingSignalsBeatLocationChecks() {
        // mock + VPN + wrong country: the first matching rule (mock) is reported
        Decision d = decide(base().mock(true).vpn(true).ipCountry("US").at(20, 5).build());
        assertEquals(Code.MOCK_LOCATION, d.code());
    }
}

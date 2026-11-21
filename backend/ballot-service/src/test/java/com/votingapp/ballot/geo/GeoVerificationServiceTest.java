package com.votingapp.ballot.geo;

import com.votingapp.ballot.client.VoterServiceClient;
import com.votingapp.ballot.geo.dto.GeoCheckRequest;
import com.votingapp.ballot.geo.dto.GeoCheckResponse;
import com.votingapp.common.enums.NigerianState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Wires GeoRuntime + GeoVerificationService + GeoPassGate together without Spring.
 * Fixture map: country lng 0..10 / lat 0..10; Lagos (2..4); Ikeja (2..3 x 2..3); Surulere (3..4 x 2..3).
 */
class GeoVerificationServiceTest {

    private static final Instant NOW = Instant.parse("2027-02-20T10:00:00Z");
    private static final String SECRET = "0123456789abcdef0123456789abcdef-test-secret";
    private static final String GATEWAY_SAW = "41.58.0.9"; // a public address, as the gateway would append it

    private final UUID voterId = UUID.randomUUID();
    private final UUID cycleId = UUID.randomUUID();
    private Path dir;
    private Clock clock;

    @BeforeEach
    void setUp() throws Exception {
        clock = Clock.fixed(NOW, ZoneOffset.UTC);
        dir = Files.createTempDirectory("geo-test");
        Files.writeString(dir.resolve("nga-country.geojson"), fc(feature("Nigeria", square(0, 0, 10, 10))));
        Files.writeString(dir.resolve("nga-adm1.geojson"), fc(feature("Lagos", square(2, 2, 4, 4))));
        Files.writeString(dir.resolve("nga-adm2.geojson"),
                fc(feature("Ikeja", square(2, 2, 3, 3)), feature("Surulere", square(3, 2, 4, 3))));
    }

    // ------------------------------------------------------------------ helpers

    private static String square(double x1, double y1, double x2, double y2) {
        return "{\"type\":\"Polygon\",\"coordinates\":[[[" + x1 + "," + y1 + "],[" + x2 + "," + y1 + "],["
                + x2 + "," + y2 + "],[" + x1 + "," + y2 + "],[" + x1 + "," + y1 + "]]]}";
    }

    private static String feature(String name, String geometry) {
        return "{\"type\":\"Feature\",\"properties\":{\"shapeName\":\"" + name + "\"},\"geometry\":" + geometry + "}";
    }

    private static String fc(String... features) {
        return "{\"type\":\"FeatureCollection\",\"features\":[" + String.join(",", features) + "]}";
    }

    private GeoProperties props(boolean enforcement, String secret, boolean requireIpDb, String torList,
                                String hostingList, boolean allowPrivate) {
        return new GeoProperties(enforcement, secret, Duration.ofMinutes(5), 500, Duration.ofMinutes(2), 300, 5000, "NG",
                1, "", requireIpDb, torList, hostingList, dir.toString(), allowPrivate);
    }

    private GeoProperties onProps() {
        return props(true, SECRET, false, "", "", false);
    }

    private VoterServiceClient.VoterProfileSnapshot approvedIkeja() {
        return new VoterServiceClient.VoterProfileSnapshot(voterId, "AIN-1", NigerianState.LAGOS, "Ikeja LGA", "Ward 3",
                null, null, "APPROVED");
    }

    private GeoVerificationService service(GeoProperties p, VoterServiceClient voters) throws Exception {
        return new GeoVerificationService(new GeoRuntime(p), p, voters, clock);
    }

    private GeoCheckRequest at(double lat, double lng) {
        return new GeoCheckRequest(cycleId, lat, lng, 10.0, NOW.minusSeconds(5), Boolean.FALSE, Boolean.FALSE);
    }

    private GeoCheckResponse check(GeoVerificationService s, GeoCheckRequest r, String xff, String remote) {
        return s.check(voterId, r, xff, remote);
    }

    // ------------------------------------------------------------------ enforcement off

    @Test
    void whenNotEnforcedNothingIsCheckedAndNoPassIsNeeded() throws Exception {
        GeoProperties p = props(false, "", true, "", "", false);
        GeoRuntime rt = new GeoRuntime(p);
        GeoVerificationService s = new GeoVerificationService(rt, p, id -> { throw new AssertionError("must not call voter-service"); }, clock);

        GeoCheckResponse r = check(s, at(50, 50), null, "10.0.0.1");
        assertTrue(r.allowed());
        assertEquals("OFF", r.level());
        assertEquals(null, r.geoPass());
        new GeoPassGate(rt, clock).require(null, voterId, cycleId); // no-op, must not throw
    }

    // ------------------------------------------------------------------ the happy path and the pass

    @Test
    void voterInsideTheirLgaGetsAPassThatTheGateAccepts() throws Exception {
        GeoProperties p = onProps();
        GeoRuntime rt = new GeoRuntime(p);
        GeoVerificationService s = new GeoVerificationService(rt, p, id -> approvedIkeja(), clock);
        GeoPassGate gate = new GeoPassGate(rt, clock);

        GeoCheckResponse r = check(s, at(2.5, 2.5), "1.1.1.1, " + GATEWAY_SAW, "10.0.0.5");
        assertTrue(r.allowed());
        assertEquals("LGA", r.level());
        assertNotNull(r.geoPass());
        assertEquals(NOW.plus(Duration.ofMinutes(5)), r.expiresAt());
        gate.require(r.geoPass(), voterId, cycleId); // accepted
    }

    @Test
    void theGateRejectsMissingTamperedForeignAndExpiredPasses() throws Exception {
        GeoProperties p = onProps();
        GeoRuntime rt = new GeoRuntime(p);
        GeoVerificationService s = new GeoVerificationService(rt, p, id -> approvedIkeja(), clock);
        GeoPassGate gate = new GeoPassGate(rt, clock);
        String pass = check(s, at(2.5, 2.5), GATEWAY_SAW, "10.0.0.5").geoPass();

        assertEquals(GeoPassRequiredException.REQUIRED,
                assertThrows(GeoPassRequiredException.class, () -> gate.require(null, voterId, cycleId)).code());
        assertEquals(GeoPassRequiredException.REQUIRED,
                assertThrows(GeoPassRequiredException.class, () -> gate.require("  ", voterId, cycleId)).code());
        assertEquals(GeoPassRequiredException.INVALID,
                assertThrows(GeoPassRequiredException.class, () -> gate.require(pass + "x", voterId, cycleId)).code());
        // a pass cannot be lent to another voter or reused for another election
        assertEquals(GeoPassRequiredException.INVALID,
                assertThrows(GeoPassRequiredException.class, () -> gate.require(pass, UUID.randomUUID(), cycleId)).code());
        assertEquals(GeoPassRequiredException.INVALID,
                assertThrows(GeoPassRequiredException.class, () -> gate.require(pass, voterId, UUID.randomUUID())).code());
        // five minutes later it has expired
        GeoPassGate later = new GeoPassGate(rt, Clock.fixed(NOW.plus(Duration.ofMinutes(5)), ZoneOffset.UTC));
        assertEquals(GeoPassRequiredException.EXPIRED,
                assertThrows(GeoPassRequiredException.class, () -> later.require(pass, voterId, cycleId)).code());
    }

    // ------------------------------------------------------------------ wrong place / VPN

    @Test
    void voterInAnotherLgaIsBlockedAndGetsNoPass() throws Exception {
        GeoVerificationService s = service(onProps(), id -> approvedIkeja());
        GeoCheckResponse r = check(s, at(2.5, 3.5), GATEWAY_SAW, "10.0.0.5"); // Surulere
        assertFalse(r.allowed());
        assertEquals("OUTSIDE_LGA", r.code());
        assertFalse(r.retryable());
        assertEquals(null, r.geoPass());
    }

    @Test
    void hostingRangesAndTorExitsAreBlocked() throws Exception {
        Path hosting = Files.writeString(dir.resolve("hosting.txt"), "# vpn / datacenter\n203.0.113.0/24\n");
        Path tor = Files.writeString(dir.resolve("tor.txt"), "198.51.100.77\n");
        GeoVerificationService s = service(props(true, SECRET, false, tor.toString(), hosting.toString(), false), id -> approvedIkeja());

        assertEquals("VPN_IP", check(s, at(2.5, 2.5), "203.0.113.9", "10.0.0.5").code());
        assertEquals("VPN_IP", check(s, at(2.5, 2.5), "198.51.100.77", "10.0.0.5").code());
        assertTrue(check(s, at(2.5, 2.5), GATEWAY_SAW, "10.0.0.5").allowed());
    }

    @Test
    void aSpoofedLeftmostForwardedForAddressChangesNothing() throws Exception {
        Path hosting = Files.writeString(dir.resolve("hosting.txt"), "203.0.113.0/24\n");
        GeoVerificationService s = service(props(true, SECRET, false, "", hosting.toString(), false), id -> approvedIkeja());

        // client claims a hosting IP at the left; the gateway appended the real (clean) address
        assertTrue(check(s, at(2.5, 2.5), "203.0.113.9, " + GATEWAY_SAW, "10.0.0.5").allowed());
        // the real address (appended last) is the hosting one: blocked, whatever the client claims first
        assertEquals("VPN_IP", check(s, at(2.5, 2.5), GATEWAY_SAW + ", 203.0.113.9", "10.0.0.5").code());
    }

    @Test
    void phoneReportedFlagsOnlyMakeTheCheckStricter() throws Exception {
        GeoVerificationService s = service(onProps(), id -> approvedIkeja());
        GeoCheckRequest mock = new GeoCheckRequest(cycleId, 2.5, 2.5, 10.0, NOW.minusSeconds(5), Boolean.TRUE, Boolean.FALSE);
        GeoCheckRequest vpn = new GeoCheckRequest(cycleId, 2.5, 2.5, 10.0, NOW.minusSeconds(5), Boolean.FALSE, Boolean.TRUE);
        assertEquals("MOCK_LOCATION", check(s, mock, GATEWAY_SAW, "10.0.0.5").code());
        assertEquals("VPN_DEVICE", check(s, vpn, GATEWAY_SAW, "10.0.0.5").code());
        // a phone saying "no VPN, no mock" proves nothing on its own: the other checks still apply
        assertEquals("OUTSIDE_LGA", check(s, at(2.5, 3.5), GATEWAY_SAW, "10.0.0.5").code());
    }

    @Test
    void privateAddressesAreRefusedUnlessAllowedForDevelopment() throws Exception {
        GeoVerificationService strict = service(onProps(), id -> approvedIkeja());
        assertEquals("IP_UNKNOWN", check(strict, at(2.5, 2.5), null, "10.0.0.5").code());

        GeoVerificationService dev = service(props(true, SECRET, false, "", "", true), id -> approvedIkeja());
        assertTrue(check(dev, at(2.5, 2.5), null, "10.0.0.5").allowed());
    }

    @Test
    void weakOrOldGpsFixesAreRetryableNotFatal() throws Exception {
        GeoVerificationService s = service(onProps(), id -> approvedIkeja());
        GeoCheckResponse weak = check(s, new GeoCheckRequest(cycleId, 2.5, 2.5, 900.0, NOW.minusSeconds(5), false, false), GATEWAY_SAW, "10.0.0.5");
        assertEquals("GPS_WEAK", weak.code());
        assertTrue(weak.retryable());
        GeoCheckResponse old = check(s, new GeoCheckRequest(cycleId, 2.5, 2.5, 10.0, NOW.minusSeconds(900), false, false), GATEWAY_SAW, "10.0.0.5");
        assertEquals("GPS_STALE", old.code());
        assertTrue(old.retryable());
    }

    @Test
    void hourlyReloadPicksUpNewRangesAndSurvivesABrokenFile() throws Exception {
        Path hosting = Files.writeString(dir.resolve("hosting.txt"), "# empty for now\n");
        GeoProperties p = props(true, SECRET, false, "", hosting.toString(), false);
        GeoRuntime rt = new GeoRuntime(p);
        GeoVerificationService s = new GeoVerificationService(rt, p, id -> approvedIkeja(), clock);
        assertTrue(check(s, at(2.5, 2.5), "203.0.113.9", "10.0.0.5").allowed());

        Files.writeString(hosting, "203.0.113.0/24\n");   // the update script rewrote the file
        rt.reloadLists();
        assertEquals("VPN_IP", check(s, at(2.5, 2.5), "203.0.113.9", "10.0.0.5").code());

        Files.delete(hosting);                              // file vanishes: keep what we had
        rt.reloadLists();
        assertEquals("VPN_IP", check(s, at(2.5, 2.5), "203.0.113.9", "10.0.0.5").code());
    }

    // ------------------------------------------------------------------ the voter record

    @Test
    void unapprovedMissingOrUnreachableVotersNeverGetAPass() throws Exception {
        VoterServiceClient.VoterProfileSnapshot pending = new VoterServiceClient.VoterProfileSnapshot(
                voterId, "AIN-1", NigerianState.LAGOS, "Ikeja", "Ward 3", null, null, "PENDING_VERIFICATION");
        assertThrows(ResponseStatusException.class,
                () -> check(service(onProps(), id -> pending), at(2.5, 2.5), GATEWAY_SAW, "10.0.0.5"));
        assertThrows(IllegalArgumentException.class,
                () -> check(service(onProps(), id -> null), at(2.5, 2.5), GATEWAY_SAW, "10.0.0.5"));
        assertThrows(VoterServiceClient.VoterServiceUnavailableException.class,
                () -> check(service(onProps(), id -> { throw new VoterServiceClient.VoterServiceUnavailableException("down", null); }),
                        at(2.5, 2.5), GATEWAY_SAW, "10.0.0.5"));
    }

    @Test
    void voterWhoseLgaIsNotInTheDatasetIsCheckedAtStateLevel() throws Exception {
        VoterServiceClient.VoterProfileSnapshot odd = new VoterServiceClient.VoterProfileSnapshot(
                voterId, "AIN-1", NigerianState.LAGOS, "Some Old Name", "Ward 3", null, null, "APPROVED");
        GeoVerificationService s = service(onProps(), id -> odd);
        GeoCheckResponse r = check(s, at(2.5, 3.5), GATEWAY_SAW, "10.0.0.5");
        assertTrue(r.allowed());
        assertEquals("STATE", r.level());
        assertEquals("OUTSIDE_STATE", check(s, at(8, 8), GATEWAY_SAW, "10.0.0.5").code());
    }

    // ------------------------------------------------------------------ startup validation

    @Test
    void enforcementRefusesToStartWithAnUnsafeSetup() {
        assertThrows(IllegalArgumentException.class, () -> new GeoRuntime(props(true, "", false, "", "", false)));      // no secret
        assertThrows(IllegalArgumentException.class, () -> new GeoRuntime(props(true, "short", false, "", "", false))); // short secret
        assertThrows(IllegalStateException.class, () -> new GeoRuntime(props(true, SECRET, true, "", "", false)));      // no IP database
        assertThrows(IllegalStateException.class,
                () -> new GeoRuntime(props(true, SECRET, false, dir.resolve("missing.txt").toString(), "", false)));    // unreadable list
    }

    @Test
    void lgaNamesComeFromTheLoadedBoundaries() throws Exception {
        GeoRuntime rt = new GeoRuntime(onProps());
        assertEquals(List.of("Ikeja", "Surulere"), rt.boundaries().lgaNames(NigerianState.LAGOS));
    }
}

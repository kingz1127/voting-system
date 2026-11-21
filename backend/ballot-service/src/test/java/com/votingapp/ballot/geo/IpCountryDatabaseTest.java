package com.votingapp.ballot.geo;

import com.votingapp.ballot.client.VoterServiceClient;
import com.votingapp.ballot.geo.core.ClientIp;
import com.votingapp.ballot.geo.dto.GeoCheckRequest;
import com.votingapp.ballot.geo.dto.GeoCheckResponse;
import com.votingapp.common.enums.NigerianState;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the REAL MaxMind reader against src/test/resources/geo/test-country.mmdb
 * (built by tools/make-test-mmdb.py: 41.58.0.0/16 = NG, 8.8.8.0/24 = US, 81.2.69.0/24 = GB).
 */
class IpCountryDatabaseTest {

    private static final Instant NOW = Instant.parse("2027-02-20T10:00:00Z");
    private static final String SECRET = "0123456789abcdef0123456789abcdef-test-secret";

    private static File testDatabase() throws Exception {
        Path tmp = Files.createTempFile("test-country", ".mmdb");
        try (InputStream in = IpCountryDatabaseTest.class.getClassLoader().getResourceAsStream("geo/test-country.mmdb")) {
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
        }
        return tmp.toFile();
    }

    private static String country(MaxMindCountryLookup l, String ip) {
        return l.country(ClientIp.parseLiteral(ip).orElseThrow()).orElse(null);
    }

    @Test
    void looksUpCountriesFromTheOfflineDatabase() throws Exception {
        try (MaxMindCountryLookup l = new MaxMindCountryLookup(testDatabase())) {
            assertEquals("NG", country(l, "41.58.12.34"));
            assertEquals("US", country(l, "8.8.8.8"));
            assertEquals("GB", country(l, "81.2.69.160"));
            assertEquals(null, country(l, "1.2.3.4"), "an address outside every range is unknown");
        }
    }

    @Test
    void fullCheckBlocksForeignIpsAndAsksToRetryWhenTheCountryIsUnknown() throws Exception {
        Path boundaries = Files.createTempDirectory("geo-ip-test");
        Files.writeString(boundaries.resolve("nga-country.geojson"), "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\","
                + "\"properties\":{\"name\":\"Nigeria\"},\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[[[0,0],[10,0],[10,10],[0,10],[0,0]]]}}]}");
        GeoProperties p = new GeoProperties(true, SECRET, Duration.ofMinutes(5), 500, Duration.ofMinutes(2), 300, 5000, "NG", 1,
                testDatabase().getAbsolutePath(), true, "", "", boundaries.toString(), false);
        UUID voterId = UUID.randomUUID();
        VoterServiceClient.VoterProfileSnapshot voter = new VoterServiceClient.VoterProfileSnapshot(
                voterId, "AIN-1", NigerianState.LAGOS, "Ikeja", "Ward 3", null, null, "APPROVED");
        GeoVerificationService s = new GeoVerificationService(new GeoRuntime(p), p, id -> voter, Clock.fixed(NOW, ZoneOffset.UTC));
        GeoCheckRequest req = new GeoCheckRequest(UUID.randomUUID(), 5.0, 5.0, 10.0, NOW.minusSeconds(5), false, false);

        GeoCheckResponse ok = s.check(voterId, req, "41.58.12.34", "10.0.0.5");
        assertTrue(ok.allowed());
        assertEquals("COUNTRY", ok.level()); // no state boundaries installed: country-level fallback

        GeoCheckResponse us = s.check(voterId, req, "8.8.8.8", "10.0.0.5");
        assertFalse(us.allowed());
        assertEquals("IP_COUNTRY", us.code());
        assertFalse(us.retryable());
        assertEquals("IP_COUNTRY", s.check(voterId, req, "81.2.69.160", "10.0.0.5").code());

        GeoCheckResponse unknown = s.check(voterId, req, "1.2.3.4", "10.0.0.5");
        assertEquals("IP_UNKNOWN", unknown.code());
        assertTrue(unknown.retryable());
    }
}

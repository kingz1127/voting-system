package com.votingapp.ballot.geo;

import com.votingapp.ballot.geo.core.BoundaryIndex;
import com.votingapp.ballot.geo.core.CidrSet;
import com.votingapp.ballot.geo.core.GeoDecisionEngine;
import com.votingapp.ballot.geo.core.GeoPass;
import com.votingapp.ballot.geo.core.IpCountryLookup;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Loads everything the location check needs once at startup: boundaries, the
 * offline IP database, the Tor / hosting lists and the pass signer.
 *
 * With app.geo.enforcement=true a bad setup stops the service from starting,
 * rather than silently running with weaker checks.
 */
@Component
public class GeoRuntime {

    private static final Logger log = LoggerFactory.getLogger(GeoRuntime.class);

    private final GeoProperties props;
    private final BoundaryIndex boundaries;
    private final IpCountryLookup ipCountry; // null = no IP database
    // volatile: replaced by the hourly reload while requests are being served
    private volatile CidrSet tor;
    private volatile CidrSet hosting;
    private final GeoPass pass;              // null = enforcement off
    private final GeoDecisionEngine engine;

    public GeoRuntime(GeoProperties props) throws IOException {
        this.props = props;
        this.boundaries = loadBoundaries(props.boundariesDir());
        for (String w : boundaries.warnings()) {
            log.warn("Geo boundaries: {}", w);
        }
        this.ipCountry = openIpDatabase(props.geoipDbPath());
        this.tor = loadCidrs(props.torExitListPath(), "Tor exit list");
        this.hosting = loadCidrs(props.datacenterCidrsPath(), "datacenter/VPN ranges");

        if (props.enforcement()) {
            if (!boundaries.hasCountry()) {
                throw new IllegalStateException("app.geo.enforcement=true but no country outline (geo/nga-country.geojson) was found");
            }
            if (ipCountry == null && props.requireIpDatabase()) {
                throw new IllegalStateException("app.geo.enforcement=true needs the offline IP database. Set app.geo.geoip-db-path "
                        + "to a GeoLite2-Country .mmdb file, or set app.geo.require-ip-database=false to run GPS-only (weaker).");
            }
            this.pass = new GeoPass(props.passSecret()); // throws if the secret is missing or short
        } else {
            this.pass = null;
        }

        this.engine = new GeoDecisionEngine(new GeoDecisionEngine.Settings(
                props.countryCode(), props.maxAccuracyMeters(), props.maxFixAge(), Duration.ofSeconds(30),
                props.borderBufferMeters(), props.countryBufferMeters(), ipCountry != null, props.allowPrivateIp()));

        log.info("Geo: enforcement={} country={} states={} lgas={} ipDatabase={} torEntries={} hostingEntries={}",
                props.enforcement() ? "ON" : "OFF", boundaries.hasCountry(), boundaries.stateCount(),
                boundaries.lgaCount(), ipCountry != null, tor.size(), hosting.size());
        if (boundaries.hasStates() && boundaries.stateCount() != 37) {
            log.warn("Geo: expected 37 states (36 + FCT) but loaded {}", boundaries.stateCount());
        }
        if (boundaries.hasLgas() && boundaries.lgaCount() < 750) {
            log.warn("Geo: expected about 774 LGAs but loaded {}: some voters will fall back to state-level checks",
                    boundaries.lgaCount());
        }
        if (props.enforcement() && !boundaries.hasLgas()) {
            log.warn("Geo: no LGA boundaries installed: voters are checked at STATE level only. Run tools/fetch-boundaries.sh.");
        }
    }

    public boolean enforced() { return props.enforcement(); }
    public BoundaryIndex boundaries() { return boundaries; }
    public GeoDecisionEngine engine() { return engine; }
    public GeoPass pass() { return pass; }

    public Optional<String> countryOf(InetAddress ip) {
        return ipCountry == null ? Optional.empty() : ipCountry.country(ip);
    }

    public boolean isAnonymizer(InetAddress ip) {
        return tor.contains(ip) || hosting.contains(ip);
    }

    /**
     * Tor exit nodes and VPN/hosting ranges change daily. Re-reads the two files (refreshed by
     * tools/update-ip-lists.sh) so no restart is needed. A failed reload keeps the previous lists.
     */
    @Scheduled(fixedDelayString = "${app.geo.list-reload-interval-ms:3600000}",
            initialDelayString = "${app.geo.list-reload-interval-ms:3600000}")
    void reloadLists() {
        try {
            if (props.torExitListPath() != null && !props.torExitListPath().isBlank()) {
                tor = loadCidrs(props.torExitListPath(), "Tor exit list");
            }
            if (props.datacenterCidrsPath() != null && !props.datacenterCidrsPath().isBlank()) {
                hosting = loadCidrs(props.datacenterCidrsPath(), "datacenter/VPN ranges");
            }
            log.info("Geo: IP lists reloaded (tor={}, hosting={})", tor.size(), hosting.size());
        } catch (IOException | RuntimeException e) {
            log.warn("Geo: keeping the previous IP lists, reload failed: {}", e.getMessage());
        }
    }

    @PreDestroy
    void close() throws IOException {
        if (ipCountry instanceof AutoCloseable c) {
            try {
                c.close();
            } catch (Exception e) {
                log.debug("Closing IP database failed: {}", e.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------ loading

    private static BoundaryIndex loadBoundaries(String dir) throws IOException {
        try (InputStream country = open(dir, "nga-country.geojson");
             InputStream states = open(dir, "nga-adm1.geojson");
             InputStream lgas = open(dir, "nga-adm2.geojson")) {
            return BoundaryIndex.load(country, states, lgas);
        }
    }

    /** External directory first (app.geo.boundaries-dir), then the bundled classpath copy. */
    private static InputStream open(String dir, String name) throws IOException {
        if (dir != null && !dir.isBlank()) {
            Path p = Path.of(dir, name);
            if (Files.isReadable(p)) {
                return Files.newInputStream(p);
            }
        }
        ClassPathResource r = new ClassPathResource("geo/" + name);
        return r.exists() ? r.getInputStream() : null;
    }

    private static IpCountryLookup openIpDatabase(String path) throws IOException {
        if (path == null || path.isBlank()) {
            return null;
        }
        File f = new File(path);
        if (!f.isFile() || !f.canRead()) {
            throw new IllegalStateException("app.geo.geoip-db-path is set but not readable: " + path);
        }
        return new MaxMindCountryLookup(f);
    }

    private static CidrSet loadCidrs(String path, String what) throws IOException {
        if (path == null || path.isBlank()) {
            return CidrSet.empty();
        }
        Path p = Path.of(path);
        if (!Files.isReadable(p)) {
            throw new IllegalStateException("Configured " + what + " file is not readable: " + path);
        }
        List<String> lines = Files.readAllLines(p);
        return CidrSet.parse(lines);
    }
}

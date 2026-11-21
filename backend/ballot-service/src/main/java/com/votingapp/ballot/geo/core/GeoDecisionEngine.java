package com.votingapp.ballot.geo.core;

import com.votingapp.common.enums.NigerianState;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Decides whether a voter may vote from where they are. Pure logic: no Spring,
 * no network, so it is fully unit-tested.
 *
 * Block (not retryable): fake location, VPN on the phone, VPN/proxy/Tor/hosting IP,
 * IP outside Nigeria, GPS outside Nigeria, GPS outside the registered area.
 * Retry: no/old/weak GPS fix, IP country unknown.
 * Fallback (allowed at a coarser level): voter's LGA or state has no boundary data.
 */
public final class GeoDecisionEngine {

    public enum Code {
        OK, GPS_MISSING, GPS_STALE, GPS_WEAK, MOCK_LOCATION, VPN_DEVICE, VPN_IP,
        IP_COUNTRY, IP_UNKNOWN, GPS_COUNTRY, OUTSIDE_LGA, OUTSIDE_STATE
    }

    public enum Level { LGA, STATE, COUNTRY }

    public record Settings(
            String countryCode,
            double maxAccuracyMeters,
            Duration maxFixAge,
            Duration maxFutureSkew,
            /** Tolerance on LGA / state edges (datasets are simplified). */
            double borderBufferMeters,
            /** Wider tolerance on the country edge (the bundled outline is coarse). */
            double countryBufferMeters,
            boolean ipDatabaseAvailable,
            boolean allowPrivateIp
    ) {
        public static Settings defaults() {
            return new Settings("NG", 500, Duration.ofMinutes(2), Duration.ofSeconds(30), 300, 5_000, true, false);
        }
    }

    public record Input(
            Double latitude,
            Double longitude,
            Double accuracyMeters,
            Instant capturedAt,
            Boolean mockLocation,
            Boolean vpnActive,
            boolean ipPrivate,
            /** ISO country of the request IP, null when unknown. */
            String ipCountry,
            boolean ipAnonymizer,
            /** Voter's registered state (enum name) and LGA (free text, matched by normalised name). */
            String voterState,
            String voterLga
    ) {
    }

    public record Decision(boolean allowed, Code code, boolean retryable, Level level, String message) {
        static Decision ok(Level level) {
            return new Decision(true, Code.OK, false, level, "Location verified.");
        }

        static Decision block(Code code, String message) {
            return new Decision(false, code, false, null, message);
        }

        static Decision retry(Code code, String message) {
            return new Decision(false, code, true, null, message);
        }
    }

    private final Settings s;

    public GeoDecisionEngine(Settings settings) {
        this.s = settings;
    }

    public Decision decide(Input in, Instant now, BoundaryIndex index) {
        // ---- the GPS fix itself ----
        if (in.latitude() == null || in.longitude() == null
                || in.latitude() < -90 || in.latitude() > 90 || in.longitude() < -180 || in.longitude() > 180
                || in.accuracyMeters() == null || in.accuracyMeters() < 0) {
            return Decision.retry(Code.GPS_MISSING, "We could not read your location. Turn on location and try again.");
        }
        if (in.capturedAt() == null) {
            return Decision.retry(Code.GPS_STALE, "Your location reading is out of date. Try again.");
        }
        Duration age = Duration.between(in.capturedAt(), now);
        if (age.compareTo(s.maxFixAge()) > 0 || age.compareTo(s.maxFutureSkew().negated()) < 0) {
            return Decision.retry(Code.GPS_STALE, "Your location reading is out of date. Try again.");
        }
        if (in.accuracyMeters() > s.maxAccuracyMeters()) {
            return Decision.retry(Code.GPS_WEAK,
                    "Your GPS signal is too weak. Move outdoors or near a window and try again.");
        }

        // ---- spoofing signals reported by the phone ----
        if (Boolean.TRUE.equals(in.mockLocation())) {
            return Decision.block(Code.MOCK_LOCATION, "A fake or mock location was detected. Turn it off to vote.");
        }
        if (Boolean.TRUE.equals(in.vpnActive())) {
            return Decision.block(Code.VPN_DEVICE, "A VPN is active on this phone. Turn it off to vote.");
        }

        // ---- the network the request really came from (cannot be forged by the app) ----
        if (in.ipPrivate()) {
            if (!s.allowPrivateIp()) {
                return Decision.block(Code.IP_UNKNOWN, "We could not confirm your network location.");
            }
        } else {
            if (in.ipAnonymizer()) {
                return Decision.block(Code.VPN_IP,
                        "Your connection looks like a VPN, proxy or hosting network. Use your normal mobile or home internet to vote.");
            }
            if (s.ipDatabaseAvailable()) {
                if (in.ipCountry() == null) {
                    return Decision.retry(Code.IP_UNKNOWN,
                            "We could not confirm your network location. Switch between Wi-Fi and mobile data and try again.");
                }
                if (!s.countryCode().equalsIgnoreCase(in.ipCountry())) {
                    return Decision.block(Code.IP_COUNTRY, "Voting is only possible from inside Nigeria.");
                }
            }
        }

        // ---- GPS inside the country ----
        double acc = in.accuracyMeters();
        double lat = in.latitude();
        double lng = in.longitude();
        Optional<NigerianState> voterState = GeoText.stateFromEnumName(in.voterState());
        Optional<BoundaryIndex.Area> stateArea = voterState.flatMap(index::state);

        boolean inCountry = index.insideCountry(lat, lng, s.countryBufferMeters() + acc)
                // the outline is coarse: being inside the voter's own state also proves being in Nigeria
                || stateArea.map(a -> BoundaryIndex.within(a, lat, lng, s.borderBufferMeters() + acc)).orElse(false);
        if (!inCountry) {
            return Decision.block(Code.GPS_COUNTRY, "Your location is outside Nigeria.");
        }

        // ---- GPS inside the voter's registered area ----
        if (voterState.isEmpty() || stateArea.isEmpty()) {
            return Decision.ok(Level.COUNTRY);
        }
        Optional<BoundaryIndex.Area> lgaArea = index.lga(voterState.get(), in.voterLga());
        if (lgaArea.isPresent()) {
            if (!BoundaryIndex.within(lgaArea.get(), lat, lng, s.borderBufferMeters() + acc)) {
                return Decision.block(Code.OUTSIDE_LGA, "You must be inside your registered LGA to vote.");
            }
            return Decision.ok(Level.LGA);
        }
        if (!BoundaryIndex.within(stateArea.get(), lat, lng, s.borderBufferMeters() + acc)) {
            return Decision.block(Code.OUTSIDE_STATE, "You must be inside your registered state to vote.");
        }
        return Decision.ok(Level.STATE);
    }
}

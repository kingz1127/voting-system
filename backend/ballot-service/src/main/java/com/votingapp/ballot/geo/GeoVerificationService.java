package com.votingapp.ballot.geo;

import com.votingapp.ballot.client.VoterServiceClient;
import com.votingapp.ballot.geo.core.ClientIp;
import com.votingapp.ballot.geo.core.GeoDecisionEngine;
import com.votingapp.ballot.geo.core.GeoPass;
import com.votingapp.ballot.geo.dto.GeoCheckRequest;
import com.votingapp.ballot.geo.dto.GeoCheckResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetAddress;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class GeoVerificationService {

    private static final Logger log = LoggerFactory.getLogger(GeoVerificationService.class);

    private final GeoRuntime runtime;
    private final GeoProperties props;
    private final VoterServiceClient voters;
    private final Clock clock;

    public GeoVerificationService(GeoRuntime runtime, GeoProperties props, VoterServiceClient voters, Clock clock) {
        this.runtime = runtime;
        this.props = props;
        this.voters = voters;
        this.clock = clock;
    }

    /**
     * Fail-closed: if voter-service is down, VoterServiceUnavailableException is
     * thrown (HTTP 503); a check is never waved through.
     */
    public GeoCheckResponse check(UUID voterId, GeoCheckRequest req, String xForwardedFor, String remoteAddr) {
        if (!runtime.enforced()) {
            return new GeoCheckResponse(true, "OK", false, "OFF", "Location checks are switched off.", null, null);
        }

        VoterServiceClient.VoterProfileSnapshot profile = voters.getMyProfile(voterId);
        if (profile == null) {
            throw new IllegalArgumentException("No voter profile found for this account");
        }
        if (!"APPROVED".equals(profile.verificationStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your voter application is not approved yet");
        }

        Optional<InetAddress> ip = ClientIp.resolve(xForwardedFor, remoteAddr, props.trustedProxies());
        boolean ipPrivate = ip.map(ClientIp::isPrivate).orElse(true);
        String ipCountry = null;
        boolean anonymizer = false;
        if (ip.isPresent() && !ipPrivate) {
            ipCountry = runtime.countryOf(ip.get()).orElse(null);
            anonymizer = runtime.isAnonymizer(ip.get());
        }

        GeoDecisionEngine.Input input = new GeoDecisionEngine.Input(
                req.latitude(), req.longitude(), req.accuracyMeters(), req.capturedAt(),
                req.mockLocation(), req.vpnActive(), ipPrivate, ipCountry, anonymizer,
                profile.registeredState() == null ? null : profile.registeredState().name(),
                profile.registeredLga());

        Instant now = Instant.now(clock);
        GeoDecisionEngine.Decision d = runtime.engine().decide(input, now, runtime.boundaries());

        // Never log coordinates or the IP: only the outcome.
        log.info("Geo check: voter={} cycle={} allowed={} code={} level={} ipCountry={}",
                voterId, req.electionCycleId(), d.allowed(), d.code(), d.level(), ipCountry);

        if (!d.allowed()) {
            return new GeoCheckResponse(false, d.code().name(), d.retryable(), null, d.message(), null, null);
        }
        Instant expires = now.plus(props.passTtl());
        String token = runtime.pass().issue(new GeoPass.Claims(
                voterId, req.electionCycleId(), d.level().name(), now, expires));
        return new GeoCheckResponse(true, "OK", false, d.level().name(), d.message(), token, expires);
    }
}

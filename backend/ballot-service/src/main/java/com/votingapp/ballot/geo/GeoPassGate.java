package com.votingapp.ballot.geo;

import com.votingapp.ballot.geo.core.GeoPass;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Called by VoteController before a vote is cast. A no-op while
 * app.geo.enforcement=false; otherwise the request must carry a valid,
 * unexpired location pass issued to THIS voter for THIS election.
 */
@Component
public class GeoPassGate {

    private final GeoRuntime runtime;
    private final Clock clock;

    public GeoPassGate(GeoRuntime runtime, Clock clock) {
        this.runtime = runtime;
        this.clock = clock;
    }

    public void require(String token, UUID voterId, UUID electionCycleId) {
        if (!runtime.enforced()) {
            return;
        }
        if (token == null || token.isBlank()) {
            throw new GeoPassRequiredException(GeoPassRequiredException.REQUIRED,
                    "A location check is required before voting.");
        }
        GeoPass.Claims claims;
        try {
            claims = runtime.pass().verify(token, Instant.now(clock));
        } catch (GeoPass.InvalidPassException e) {
            boolean expired = e.reason() == GeoPass.Reason.EXPIRED;
            throw new GeoPassRequiredException(
                    expired ? GeoPassRequiredException.EXPIRED : GeoPassRequiredException.INVALID,
                    expired ? "Your location check expired. Check your location again."
                            : "The location check is not valid. Check your location again.");
        }
        if (!claims.userId().equals(voterId) || !claims.cycleId().equals(electionCycleId)) {
            throw new GeoPassRequiredException(GeoPassRequiredException.INVALID,
                    "The location check does not belong to this vote.");
        }
    }
}

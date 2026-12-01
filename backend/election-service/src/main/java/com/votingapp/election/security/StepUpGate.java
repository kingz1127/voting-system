package com.votingapp.election.security;

import com.votingapp.common.security.StepUpToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Requires proof that the Super Admin re-entered their password (auth-service step-up) before a force-close.
 * No-op while app.stepup.enforcement=false. With enforcement on, the service refuses to start without a secret.
 */
@Component
public class StepUpGate {

    private final StepUpToken tokens; // null when not enforcing
    private final Clock clock;

    public StepUpGate(@Value("${app.stepup.enforcement:false}") boolean enforcement,
                      @Value("${app.stepup.secret:}") String secret,
                      Clock clock) {
        this.clock = clock;
        if (enforcement) {
            if (secret == null || secret.length() < StepUpToken.MIN_SECRET_LENGTH) {
                throw new IllegalStateException("app.stepup.enforcement=true needs app.stepup.secret (STEPUP_SECRET) of 32+ characters, "
                        + "the same value as auth-service");
            }
            this.tokens = new StepUpToken(secret);
        } else {
            this.tokens = null;
        }
    }

    public boolean enforced() {
        return tokens != null;
    }

    public void requireForForceClose(String token, UUID closerId, UUID electionCycleId) {
        if (tokens == null) {
            return;
        }
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Re-enter your password to confirm closing this election.");
        }
        StepUpToken.Claims c;
        try {
            c = tokens.verify(token, Instant.now(clock));
        } catch (StepUpToken.InvalidTokenException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    e.reason() == StepUpToken.Reason.EXPIRED
                            ? "Your confirmation expired. Re-enter your password."
                            : "The confirmation is not valid. Re-enter your password.");
        }
        if (!StepUpToken.matches(c, closerId, StepUpToken.ACTION_ELECTION_FORCE_CLOSE, electionCycleId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "The confirmation does not belong to this election. Re-enter your password.");
        }
    }
}

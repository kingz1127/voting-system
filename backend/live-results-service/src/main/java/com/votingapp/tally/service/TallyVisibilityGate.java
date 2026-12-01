package com.votingapp.tally.service;

import com.votingapp.common.enums.UserRole;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Decides who may read per-candidate counts and the chain export of a cycle, and when.
 *
 * <ul>
 *   <li>A force-closed (wiped) cycle always answers 410: its data was withdrawn.</li>
 *   <li>With {@code app.tally.hide-counts-before-close=true}, only ADMIN / SUPER_ADMIN may read counts
 *       while the election is still open; voters get 403 until it closes. This matches live-results,
 *       which also hides counts until close, so interim results cannot sway voters.</li>
 *   <li>With the flag off (the default, i.e. the original "public aggregate" behaviour) nothing else changes.</li>
 * </ul>
 */
@Component
public class TallyVisibilityGate {

    private final boolean hideBeforeClose;
    private final ElectionStatusCache statusCache;
    private final ElectionWipeGuard wipeGuard;

    public TallyVisibilityGate(@Value("${app.tally.hide-counts-before-close:false}") boolean hideBeforeClose,
                               ElectionStatusCache statusCache,
                               ElectionWipeGuard wipeGuard) {
        this.hideBeforeClose = hideBeforeClose;
        this.statusCache = statusCache;
        this.wipeGuard = wipeGuard;
    }

    public void requireVisible(UUID electionCycleId, UserRole role) {
        if (wipeGuard.isWiped(electionCycleId)) {
            throw new ResponseStatusException(HttpStatus.GONE,
                    "This election was force-closed; its votes and tally were withdrawn.");
        }
        if (!hideBeforeClose) {
            return;
        }
        if (role == UserRole.ADMIN || role == UserRole.SUPER_ADMIN) {
            return;
        }
        if (!statusCache.isClosed(electionCycleId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Results are published when the election closes.");
        }
    }
}

package com.votingapp.liveresults.service;

import java.util.UUID;

/** Redis key layout for live-results. Keep in one place: several classes read and write these. */
public final class LiveResultsKeys {

    private LiveResultsKeys() {
    }

    /** Last broadcast payload for one race (REST snapshot). */
    public static String snapshot(UUID cycleId, Object officeId) {
        return "live-results:snapshot:" + cycleId + ":" + officeId;
    }

    /** Set of officeIds that have a snapshot for the cycle (lets us wipe/expire without SCAN). */
    public static String officeIndex(UUID cycleId) {
        return "live-results:cycle-offices:" + cycleId;
    }

    /** Epoch millis when the cycle closed by itself; presence starts the retention window. */
    public static String closedAt(UUID cycleId) {
        return "live-results:closed-at:" + cycleId;
    }

    /** Tombstone: the cycle was force-closed and its results withdrawn. No expiry. */
    public static String wiped(UUID cycleId) {
        return "live-results:wiped:" + cycleId;
    }

    public static String raceTopic(UUID cycleId, Object officeId) {
        return "/topic/live-results/" + cycleId + "/" + officeId;
    }

    public static String cycleTopic(UUID cycleId) {
        return "/topic/live-results/" + cycleId;
    }
}

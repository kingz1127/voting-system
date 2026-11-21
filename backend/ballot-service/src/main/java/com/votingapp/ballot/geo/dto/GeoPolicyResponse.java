package com.votingapp.ballot.geo.dto;

/** Lets the app skip the location step entirely when enforcement is off (e.g. development). */
public record GeoPolicyResponse(boolean enforced, int passTtlSeconds, int maxAccuracyMeters) {
}

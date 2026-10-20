package com.votingapp.election.enums;

/**
 * Lifecycle of an election cycle.
 *
 * SCHEDULED — created, not yet started. Users can see it but cannot vote.
 * ACTIVE    — currently running. Votes are accepted.
 * CLOSED    — ended (either by scheduled close or by Super Admin force-close).
 *             Votes are rejected.
 *
 * Transitions:
 *   SCHEDULED -> ACTIVE -> CLOSED
 *   SCHEDULED -> CLOSED (early close before start, rare)
 *   ACTIVE -> CLOSED
 *
 * A CLOSED cycle cannot be reopened. If a new election is needed, create
 * a new cycle.
 */
public enum ElectionStatus {
    SCHEDULED,
    ACTIVE,
    CLOSED
}
package com.votingapp.election.enums;

/**
 * How an election cycle was closed.
 *
 * SCHEDULED — automatic close at endDateTime, driven by ElectionCloseJob.
 * FORCED    — early close by a Super Admin with a mandatory reason.
 *
 * Recorded durably on election_cycle.closure_kind. A future Audit Service
 * event will duplicate this information in the audit log, but the authoritative
 * record is on the election cycle itself.
 */
public enum ClosureKind {
    SCHEDULED,
    FORCED
}
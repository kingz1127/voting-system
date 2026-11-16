package com.votingapp.election.candidate.enums;

/**
 * Lifecycle of a candidate registration.
 *
 * PENDING  — registered by an Admin, awaiting Super Admin approval.
 * APPROVED — approved; appears on ballots for its office.
 * REJECTED — rejected by Super Admin; does not appear on ballots.
 *
 * Transitions:
 *   PENDING -> APPROVED
 *   PENDING -> REJECTED
 *
 * APPROVED and REJECTED are terminal. If a candidate needs to be changed,
 * a new candidate row is created (with a different name or party), not a
 * state change.
 */
public enum CandidateStatus {
    PENDING,
    APPROVED,
    REJECTED
}
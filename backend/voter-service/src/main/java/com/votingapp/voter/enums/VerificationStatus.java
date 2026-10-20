package com.votingapp.voter.enums;

/**
 * Lifecycle of a voter profile verification.
 *
 * PENDING_VERIFICATION — registered, awaiting review.
 * APPROVED             — review passed; jurisdiction is locked in.
 * REJECTED             — review failed; profile is unusable.
 *
 * Transitions:
 *   PENDING_VERIFICATION -> APPROVED
 *   PENDING_VERIFICATION -> REJECTED
 *
 * APPROVED and REJECTED are terminal. A rejected voter must create a new
 * profile (which requires a new app identity number), not transition back.
 * An approved voter's jurisdiction cannot be changed casually; a controlled
 * re-verification flow with its own audit will be added in a later batch if
 * the product requires it.
 */
public enum VerificationStatus {
    PENDING_VERIFICATION,
    APPROVED,
    REJECTED
}
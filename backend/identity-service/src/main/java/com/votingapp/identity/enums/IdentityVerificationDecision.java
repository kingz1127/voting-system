package com.votingapp.identity.enums;

/**
 * Outcome of an identity cross-check.
 *
 * NOT_FOUND      — no identity record exists for the given App Identity Number.
 * NAME_MISMATCH  — the record exists, but the submitted name does not match.
 * MANUAL_REVIEW  — the record exists and the name matches. Facial verification
 *                  is not implemented in Batch 5.3a, so the caller must route
 *                  the application to a human reviewer for a manual comparison
 *                  of selfies.
 * MATCH          — reserved for future use once facial verification is
 *                  integrated. It is NOT returned by the service in Batch 5.3a
 *                  even when the name matches.
 *
 * The transition from MANUAL_REVIEW to MATCH will occur when a
 * FacialMatchProvider is integrated and returns a positive match with
 * sufficient confidence. That provider is out of scope for Batch 5.
 */
public enum IdentityVerificationDecision {
    NOT_FOUND,
    NAME_MISMATCH,
    MANUAL_REVIEW,
    EMAIL_NOT_VERIFIED, MATCH
}
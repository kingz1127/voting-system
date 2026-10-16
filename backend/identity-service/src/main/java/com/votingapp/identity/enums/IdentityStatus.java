package com.votingapp.identity.enums;

/**
 * Lifecycle of a registered identity.
 *
 * ACTIVE            — usable for cross-check at voter registration.
 * FLAGGED_DUPLICATE — a possible duplicate was detected; blocked pending review.
 * REVOKED           — withdrawn by the operator or by the holder; not usable.
 *
 * Duplicate detection itself is not yet implemented (tracked as IDENT-DUP-01).
 * The enum value exists so the schema and API can express the outcome when
 * duplicate detection is added.
 */
public enum IdentityStatus {
    ACTIVE,
    FLAGGED_DUPLICATE,
    REVOKED
}
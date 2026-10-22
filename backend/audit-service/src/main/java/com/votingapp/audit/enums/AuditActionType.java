package com.votingapp.audit.enums;

/**
 * Enumeration of auditable actions. Matches the source documentation.
 *
 * DO NOT add an action type that implies modifying a vote or tally.
 * Administrative correction of configuration is an audit event; changing
 * recorded votes is not permitted by any action type.
 */
public enum AuditActionType {
    ADMIN_ASSIGNED,
    CANDIDATE_APPROVED,
    ELECTION_FORCE_CLOSED,
    VOTER_VERIFIED,
    VOTER_REJECTED,
    RECOVERY_REQUESTED,
    LOGIN_DEVICE_CHANGED,
    IDENTITY_DUPLICATE_FLAGGED
}
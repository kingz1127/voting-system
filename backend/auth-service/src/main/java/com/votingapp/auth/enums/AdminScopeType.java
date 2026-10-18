package com.votingapp.auth.enums;

/**
 * What an admin assignment scopes an admin to.
 *
 * OFFICE      — a specific office within an election cycle. `scopeValue`
 *               is the office UUID owned by election-service.
 * JURISDICTION — a jurisdiction path such as "NG/LA" or "NG/LA/IKEJA".
 *               `scopeValue` is a slash-separated path whose grammar
 *               election-service controls.
 *
 * The value of scopeValue is treated as opaque by auth-service. auth-service
 * validates the shape (non-blank, bounded length, allowed characters) but not
 * the semantics. Cross-service validation happens at the gateway.
 */
public enum AdminScopeType {
    OFFICE,
    JURISDICTION
}
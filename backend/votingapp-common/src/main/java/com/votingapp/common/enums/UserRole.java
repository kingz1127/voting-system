package com.votingapp.common.enums;

/**
 * Role assigned to every authenticated account.
 *
 * The role is embedded in the JWT and is the primary RBAC dimension.
 * Jurisdiction scoping (an Admin acting only within their assigned scope)
 * is NOT expressed here. It is a separate authorization dimension stored
 * in admin_assignment and enforced per endpoint.
 */
public enum UserRole {
    SUPER_ADMIN,
    ADMIN,
    SUPPORT,
    VOTER
}
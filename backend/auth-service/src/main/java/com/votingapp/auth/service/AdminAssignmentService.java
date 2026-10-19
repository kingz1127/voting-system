package com.votingapp.auth.service;

import com.votingapp.auth.entity.AdminAssignment;
import com.votingapp.auth.enums.AdminScopeType;

import java.util.List;
import java.util.UUID;

/**
 * Authorization grants for Admin accounts.
 *
 * Calls take user IDs (UUIDs), not login IDs, because controllers always
 * have the caller's user ID from the JWT. Services look up UserAccounts
 * internally.
 */
public interface AdminAssignmentService {

    /**
     * Assign an admin (identified by loginId) to a scope. The assigner is
     * identified by their userId (from the JWT). Only a SUPER_ADMIN can
     * assign.
     *
     * @param adminLoginId login id of the admin being assigned
     * @param scopeType    scope type
     * @param scopeValue   opaque scope string
     * @param assignerId   userId of the SUPER_ADMIN making the assignment
     * @param notes        optional free text
     * @return the created assignment
     */
    AdminAssignment assignAdmin(String adminLoginId,
                                AdminScopeType scopeType,
                                String scopeValue,
                                UUID assignerId,
                                String notes);

    /** Active assignments for an admin. */
    List<AdminAssignment> listActiveAssignments(UUID adminId);

    /**
     * Revoke an assignment. Either the original assigner or any other
     * SUPER_ADMIN may revoke.
     */
    AdminAssignment revokeAssignment(UUID assignmentId, UUID revokerId);

    /**
     * Whether the given admin has an active assignment matching this scope.
     */
    boolean isAdminScopedTo(UUID adminId, AdminScopeType scopeType, String scopeValue);
}
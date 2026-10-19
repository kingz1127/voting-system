package com.votingapp.auth.service;

import com.votingapp.auth.entity.AdminAssignment;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.enums.AdminScopeType;

import java.util.List;
import java.util.UUID;

/**
 * Authorization grants for Admin accounts.
 *
 * Assignment is a Super-Admin-only operation; revocation can be done by the
 * original assigner or by any Super Admin. The service itself performs basic
 * role checks as defense-in-depth, but the authoritative check is at the
 * controller layer (enforced by Spring Security in Batch 3.4).
 */
public interface AdminAssignmentService {

    /**
     * Assign an admin to a scope. Only a Super Admin can assign.
     *
     * @param adminLoginId    login id of the admin being assigned
     * @param scopeType       what kind of scope
     * @param scopeValue      opaque scope string (see AdminAssignment javadoc)
     * @param assignerLoginId login id of the Super Admin making the assignment
     * @param notes           optional free text (may be null)
     * @return the created assignment
     */
    AdminAssignment assignAdmin(String adminLoginId,
                                AdminScopeType scopeType,
                                String scopeValue,
                                String assignerLoginId,
                                String notes);

    /** Active assignments for an admin. */
    List<AdminAssignment> listActiveAssignments(UUID adminId);

    /**
     * Revoke an assignment. Either the original assigner or any other
     * Super Admin may revoke.
     */
    AdminAssignment revokeAssignment(UUID assignmentId, String revokerLoginId);

    /**
     * Whether the given admin has an active assignment matching this scope.
     * Returns false if the admin has no such grant.
     */
    boolean isAdminScopedTo(UUID adminId, AdminScopeType scopeType, String scopeValue);
}
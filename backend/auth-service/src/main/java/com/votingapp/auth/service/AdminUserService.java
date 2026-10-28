package com.votingapp.auth.service;

import com.votingapp.auth.dto.AdminInviteRequest;
import com.votingapp.auth.dto.AdminInviteResponse;
import com.votingapp.auth.dto.AdminUpdateRequest;
import com.votingapp.auth.dto.AdminUserResponse;

import java.util.List;
import java.util.UUID;

/**
 * Manages ADMIN accounts: create via invitation, list, update, soft delete.
 *
 * Not to be confused with {@link AdminAssignmentService}, which manages
 * the scopes attached to an existing admin. This service manages the
 * admin's existence and lifecycle.
 *
 * All operations require SUPER_ADMIN authorization. The controller enforces
 * it; this service assumes the caller has already been authorized and
 * accepts a {@code callerId} only for audit purposes.
 */
public interface AdminUserService {

    AdminInviteResponse invite(AdminInviteRequest request,
                               UUID callerId,
                               String correlationId);

    List<AdminUserResponse> listAdmins();

    AdminUserResponse getAdmin(UUID userId);

    AdminUserResponse updateAdmin(UUID userId,
                                  AdminUpdateRequest request,
                                  UUID callerId,
                                  String correlationId);

    void suspendAdmin(UUID userId, UUID callerId, String correlationId);

    void reactivateAdmin(UUID userId, UUID callerId, String correlationId);

    class AdminNotFoundException extends RuntimeException {
        public AdminNotFoundException(String message) { super(message); }
    }

    class DuplicateAdminException extends RuntimeException {
        public DuplicateAdminException(String message) { super(message); }
    }

    class InvalidAdminOperationException extends RuntimeException {
        public InvalidAdminOperationException(String message) { super(message); }
    }
}
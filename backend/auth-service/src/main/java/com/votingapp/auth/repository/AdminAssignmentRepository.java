package com.votingapp.auth.repository;

import com.votingapp.auth.entity.AdminAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AdminAssignmentRepository extends JpaRepository<AdminAssignment, UUID> {

    /** Active assignments held by a given admin. */
    List<AdminAssignment> findByAdmin_IdAndRevokedAtIsNull(UUID adminId);

    /** All assignments (active or revoked) held by a given admin. */
    List<AdminAssignment> findByAdmin_Id(UUID adminId);

    /** Whether an admin already holds this exact active scope. */
    boolean existsByAdmin_IdAndScopeTypeAndScopeValueAndRevokedAtIsNull(
            UUID adminId,
            com.votingapp.auth.enums.AdminScopeType scopeType,
            String scopeValue);
}
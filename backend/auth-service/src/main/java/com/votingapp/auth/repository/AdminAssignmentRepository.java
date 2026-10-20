package com.votingapp.auth.repository;

import com.votingapp.auth.entity.AdminAssignment;
import com.votingapp.auth.enums.AdminScopeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AdminAssignmentRepository extends JpaRepository<AdminAssignment, UUID> {

    /**
     * Active assignments for an admin.
     *
     * Uses JOIN FETCH to load `admin` and `assignedBy` in a single query.
     * Without this, accessing those associations outside the service's
     * @Transactional method (for example, while mapping to a DTO in the
     * controller) throws LazyInitializationException.
     */
    @Query("""
            SELECT a FROM AdminAssignment a
            JOIN FETCH a.admin
            JOIN FETCH a.assignedBy
            WHERE a.admin.id = :adminId AND a.revokedAt IS NULL
            """)
    List<AdminAssignment> findByAdmin_IdAndRevokedAtIsNull(
            @Param("adminId") UUID adminId);

    /** All assignments (active or revoked) held by a given admin. */
    List<AdminAssignment> findByAdmin_Id(UUID adminId);

    /** Whether an admin already holds this exact active scope. */
    boolean existsByAdmin_IdAndScopeTypeAndScopeValueAndRevokedAtIsNull(
            UUID adminId,
            AdminScopeType scopeType,
            String scopeValue);
}
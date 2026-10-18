package com.votingapp.auth.entity;

import com.votingapp.auth.enums.AdminScopeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/**
 * A single authorization grant: "this admin is allowed to act within this scope".
 *
 * Soft-deleted via `revokedAt`. The "active" filter is `revokedAt IS NULL`.
 * A scope change is a revoke + new assign, never an update, so the audit trail
 * of who held which scope when is preserved.
 *
 * scopeValue is intentionally a String. See ADR-009 (Batch 11) for why
 * auth-service does not import election-service entities.
 */
@Entity
@Table(
        name = "admin_assignment",
        indexes = {
                @Index(name = "idx_admin_assignment_admin_id", columnList = "admin_id"),
                @Index(name = "idx_admin_assignment_active", columnList = "admin_id, revoked_at")
        }
)
public class AdminAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    /**
     * The admin who holds this grant.
     * Real foreign key to user_account — both tables live in auth-service.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id", nullable = false, updatable = false)
    private UserAccount admin;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 32)
    private AdminScopeType scopeType;

    @Column(name = "scope_value", nullable = false, length = 200)
    private String scopeValue;

    /**
     * The Super Admin who made the assignment.
     * Also a real foreign key. Updatable=false because assignments are
     * immutable once created; changes are revoke + re-create.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assigned_by_admin_id", nullable = false, updatable = false)
    private UserAccount assignedBy;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "notes", length = 500)
    private String notes;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** JPA */
    protected AdminAssignment() {
    }

    public AdminAssignment(UserAccount admin,
                           AdminScopeType scopeType,
                           String scopeValue,
                           UserAccount assignedBy,
                           String notes,
                           Instant now) {
        if (admin == null) {
            throw new IllegalArgumentException("admin is required");
        }
        if (scopeType == null) {
            throw new IllegalArgumentException("scopeType is required");
        }
        if (scopeValue == null || scopeValue.isBlank()) {
            throw new IllegalArgumentException("scopeValue is required");
        }
        if (scopeValue.length() > 200) {
            throw new IllegalArgumentException("scopeValue must be at most 200 characters");
        }
        if (assignedBy == null) {
            throw new IllegalArgumentException("assignedBy is required");
        }
        if (notes != null && notes.length() > 500) {
            throw new IllegalArgumentException("notes must be at most 500 characters");
        }
        this.admin = admin;
        this.scopeType = scopeType;
        this.scopeValue = scopeValue;
        this.assignedBy = assignedBy;
        this.notes = notes;
        this.assignedAt = now;
    }

    public void revoke(Instant now) {
        if (this.revokedAt != null) {
            throw new IllegalStateException("Assignment already revoked");
        }
        this.revokedAt = now;
    }

    public boolean isActive() {
        return this.revokedAt == null;
    }

    // Getters

    public UUID getId() { return id; }
    public UserAccount getAdmin() { return admin; }
    public AdminScopeType getScopeType() { return scopeType; }
    public String getScopeValue() { return scopeValue; }
    public UserAccount getAssignedBy() { return assignedBy; }
    public Instant getAssignedAt() { return assignedAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public String getNotes() { return notes; }
    public long getVersion() { return version; }
}
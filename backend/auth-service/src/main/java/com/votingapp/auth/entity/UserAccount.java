package com.votingapp.auth.entity;

import com.votingapp.common.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "user_account",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_user_account_login_id",
                columnNames = "login_id"
        )
)
public class UserAccount {

    public UserAccount(String loginId,
                       String passwordHash,
                       UserRole role,
                       AccountStatus status,
                       String appIdentityNumber,
                       String email,
                       Instant now) {
        this(loginId, passwordHash, role, status, appIdentityNumber, email, true, now);
    }

    public enum AccountStatus {
        PENDING_VERIFICATION,
        ACTIVE,
        SUSPENDED,
        LOCKED,
        REVOKED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "login_id", nullable = false, length = 64)
    private String loginId;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 32)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AccountStatus status;

    @Column(name = "app_identity_number", length = 32)
    private String appIdentityNumber;

    @Column(name = "email", length = 320)
    private String email;

    @Column(name = "biometric_enrolled", nullable = false)
    private boolean biometricEnrolled;

    @Column(name = "first_login_completed", nullable = false)
    private boolean firstLoginCompleted;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** JPA */
    protected UserAccount() {
    }

    /**
     * Legacy constructor without email. Kept for backward compatibility with
     * callers that predate the email column. Use the email-bearing constructor
     * for new code.
     */
    public UserAccount(String loginId,
                       String passwordHash,
                       UserRole role,
                       AccountStatus status,
                       String appIdentityNumber,
                       Instant now) {
        this(loginId, passwordHash, role, status, appIdentityNumber, null, now);
    }

    /**
     * Full constructor including first-login flag.
     * Used by AdminUserServiceImpl.invite to create admins that must
     * change their password on first login.
     */
    public UserAccount(String loginId,
                       String passwordHash,
                       UserRole role,
                       AccountStatus status,
                       String appIdentityNumber,
                       String email,
                       boolean firstLoginCompleted,
                       Instant now) {
        this.loginId = loginId;
        this.passwordHash = passwordHash;
        this.role = role;
        this.status = status;
        this.appIdentityNumber = appIdentityNumber;
        this.email = email;
        this.firstLoginCompleted = firstLoginCompleted;
        this.biometricEnrolled = false;
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
        this.createdAt = now;
        this.updatedAt = now;
    }

    // Getters

    public UUID getId() { return id; }
    public String getLoginId() { return loginId; }
    public String getPasswordHash() { return passwordHash; }
    public UserRole getRole() { return role; }
    public AccountStatus getStatus() { return status; }
    public String getAppIdentityNumber() { return appIdentityNumber; }
    public boolean isBiometricEnrolled() { return biometricEnrolled; }
    public int getFailedLoginAttempts() { return failedLoginAttempts; }
    public Instant getLockedUntil() { return lockedUntil; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public String getEmail() { return email; }

    public boolean isFirstLoginCompleted() { return firstLoginCompleted; }

    public void setFirstLoginCompleted(boolean completed, Instant now) {
        this.firstLoginCompleted = completed;
        this.updatedAt = now;
    }
    
    public void setEmail(String email, Instant now) {
        this.email = email;
        this.updatedAt = now;
    }

    // Mutators

    public void setPasswordHash(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.updatedAt = now;
    }

    public void setStatus(AccountStatus status, Instant now) {
        this.status = status;
        this.updatedAt = now;
    }

    public void setBiometricEnrolled(boolean enrolled, Instant now) {
        this.biometricEnrolled = enrolled;
        this.updatedAt = now;
    }

    public void recordFailedLogin(Instant now) {
        this.failedLoginAttempts++;
        this.updatedAt = now;
    }

    public void resetFailedLogins(Instant now) {
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
        this.updatedAt = now;
    }

    public void setLoginId(String loginId, Instant now) {
        this.loginId = loginId;
        this.updatedAt = now;
    }

    public void lockUntil(Instant until, Instant now) {
        this.lockedUntil = until;
        this.updatedAt = now;
    }

    /**
     * Revoke this account completely. A revoked account can never log in,
     * re-register, or be re-activated. Only a SUPER_ADMIN can revoke.
     */
    public void revoke(Instant now, String reason) {
        if (this.status == AccountStatus.REVOKED) {
            throw new IllegalStateException("Account is already revoked");
        }
        this.status = AccountStatus.REVOKED;
        this.lockedUntil = null;
        this.failedLoginAttempts = 0;
        this.updatedAt = now;
        logRevocation(reason);
    }

    private void logRevocation(String reason) {
        java.util.logging.Logger.getLogger(UserAccount.class.getName())
                .warning("ACCOUNT REVOKED: id=" + id + " loginId=" + loginId +
                        " role=" + role + " reason=" + reason);
    }
}
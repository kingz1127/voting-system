package com.votingapp.auth.service;

import com.votingapp.auth.dto.LoginRequest;
import com.votingapp.auth.dto.LoginResponse;
import com.votingapp.auth.dto.LogoutRequest;
import com.votingapp.auth.dto.RefreshRequest;
import com.votingapp.auth.dto.RefreshResponse;

/**
 * Orchestrates login, token refresh, and logout. Composes:
 *   - UserAccountRepository (durable account lookup)
 *   - PasswordEncoder (BCrypt verification)
 *   - DeviceSessionService (Redis-backed sessions)
 *   - JwtService (access token issuance)
 *   - Clock (deterministic time)
 *
 * Refresh tokens:
 *   - Generated as 32 random bytes, base64-url encoded. Not a JWT.
 *   - Stored ONLY as a SHA-256 hex hash in the session record.
 *   - Rotated on every refresh. The previous refresh token is invalidated
 *     by overwriting the session's hash.
 *   - The client must retain both sessionId and refreshToken between calls.
 */
public interface AuthService {

    /**
     * Authenticate a user with loginId + password. Creates a session.
     *
     * @throws AuthFailedException       if loginId not found or password wrong
     * @throws AccountNotActiveException if account is not ACTIVE
     * @throws AccountLockedException    if account is temporarily locked
     * @throws DeviceSessionService.ActiveSessionExistsException if another
     *         session is active and forceLogout is false
     */
    LoginResponse login(LoginRequest request);

    /**
     * Rotate the access token and refresh token for an existing session.
     *
     * @throws InvalidRefreshTokenException if session missing, or hash mismatch
     */
    RefreshResponse refresh(RefreshRequest request);

    /**
     * Invalidate a session.
     *
     * Logout is idempotent: calling it on a nonexistent or already-expired
     * session succeeds without error. This matches user expectations ("I am
     * logged out either way") and avoids the client handling 404 for a
     * benign case.
     */
    void logout(LogoutRequest request);

    // ---- Exceptions ----

    class AuthFailedException extends RuntimeException {
        public AuthFailedException() {
            super("Invalid credentials");
        }
    }

    class AccountNotActiveException extends RuntimeException {
        public AccountNotActiveException(String status) {
            super("Account is " + status);
        }
    }

    class AccountLockedException extends RuntimeException {
        private final java.time.Instant lockedUntil;

        public AccountLockedException(java.time.Instant lockedUntil) {
            super("Account is locked until " + lockedUntil);
            this.lockedUntil = lockedUntil;
        }

        public java.time.Instant getLockedUntil() {
            return lockedUntil;
        }
    }

    class InvalidRefreshTokenException extends RuntimeException {
        public InvalidRefreshTokenException() {
            super("Refresh token invalid");
        }
    }
}
package com.votingapp.auth.service;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages active device sessions. Backed by Redis. Ephemeral by design: a
 * Redis restart forces re-login, which is acceptable for a voting system
 * (users can log in again; votes are already committed elsewhere).
 *
 * Session model: one active session per user. Logging in on a new device
 * while another session is active requires either the caller to first
 * "log out other devices" or the login endpoint to pass forceLogout=true.
 */
public interface DeviceSessionService {

    /**
     * Create a new session for a user on a device. Fails if another session
     * is already active unless forceLogout is true, in which case the
     * existing session is deleted first.
     *
     * @param userId             the user
     * @param deviceId           client-supplied device identifier (not
     *                           cryptographically trusted; used only to detect
     *                           "same device" vs "different device")
     * @param refreshTokenHash   SHA-256 hex of the refresh token to bind
     * @param ipHash             SHA-256 hex of the client IP (or null if unknown)
     * @param forceLogout        whether to log out any existing session
     * @return                   the created session id
     */
    UUID createSession(UUID userId,
                       String deviceId,
                       String refreshTokenHash,
                       String ipHash,
                       boolean forceLogout);

    /**
     * Replace the refresh-token hash for an existing session. Used during
     * refresh-token rotation. Does not change the session id. Extends TTL.
     */
    void rotateRefreshToken(UUID sessionId, String newRefreshTokenHash);

    /**
     * Look up a session by id. Returns empty if missing or expired.
     */
    Optional<SessionInfo> findSession(UUID sessionId);

    /**
     * Find the current session id for a user, if any.
     */
    Optional<UUID> findActiveSessionIdForUser(UUID userId);

    /**
     * Touch lastSeenAt for a session. Called from the JWT filter on each
     * authenticated request. Best-effort: does not fail the request if Redis
     * is slow.
     */
    void touch(UUID sessionId);

    /**
     * Delete a session. Used by logout, and by createSession when forceLogout
     * is true and there is an existing session.
     */
    void deleteSession(UUID sessionId);


    /**
     * Delete all sessions for a user. Used by recovery completion to
     * invalidate any session that existed before the recovery (defence
     * in depth — the cooling-off window is meant to make this
     * unnecessary, but we invalidate anyway).
     *
     * <p>No-op if the user has no sessions. Idempotent.
     */
    void deleteAllSessionsForUser(UUID userId);

    /**
     * Immutable snapshot of session data stored in Redis.
     */
    record SessionInfo(
            UUID sessionId,
            UUID userId,
            String deviceId,
            String refreshTokenHash,
            String ipHash,
            long createdAtEpochMs,
            long lastSeenAtEpochMs
    ) {}

    /**
     * Thrown when createSession is called without forceLogout but a session
     * already exists. The login endpoint maps this to HTTP 409.
     */
    class ActiveSessionExistsException extends RuntimeException {
        private final UUID existingSessionId;

        public ActiveSessionExistsException(UUID existingSessionId) {
            super("Another device is already logged in");
            this.existingSessionId = existingSessionId;
        }

        public UUID getExistingSessionId() {
            return existingSessionId;
        }
    }
}
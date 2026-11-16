package com.votingapp.auth.service.impl;

import com.votingapp.auth.service.DeviceSessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class DeviceSessionServiceImpl implements DeviceSessionService {

    private static final Logger log = LoggerFactory.getLogger(DeviceSessionServiceImpl.class);

    private static final String SESSION_PREFIX = "auth:session:";
    private static final String USER_INDEX_PREFIX = "auth:user-sessions:";
    private static final String K_USER_ID = "userId";
    private static final String K_DEVICE_ID = "deviceId";
    private static final String K_REFRESH_HASH = "refreshTokenHash";
    private static final String K_IP_HASH = "ipHash";
    private static final String K_CREATED = "createdAt";
    private static final String K_LAST_SEEN = "lastSeenAt";

    private final StringRedisTemplate redis;
    private final Clock clock;
    private final Duration sessionTtl;

    private static final String LOGIN_LOCK_PREFIX = "auth:login-lock:";

    /** Roles that may NOT be signed in on two devices at once. Field-injected so the constructor is unchanged. */
    @Value("${app.session.single-device-roles:VOTER,SUPER_ADMIN}")
    private List<String> singleDeviceRoles = List.of("VOTER", "SUPER_ADMIN");

    /** An account with no session activity for this long no longer blocks a new device. */
    @Value("${app.session.active-window:PT1H}")
    private Duration activeWindow = Duration.ofHours(1);

    public DeviceSessionServiceImpl(StringRedisTemplate redis,
                                    Clock clock,
                                    @Value("${app.session.ttl:P7D}") Duration sessionTtl) {
        if (sessionTtl.isNegative() || sessionTtl.isZero()) {
            throw new IllegalArgumentException("app.session.ttl must be positive");
        }
        this.redis = redis;
        this.clock = clock;
        this.sessionTtl = sessionTtl;
    }

    @Override
    public UUID createSession(UUID userId,
                              String deviceId,
                              String refreshTokenHash,
                              String ipHash,
                              boolean forceLogout) {
        requireNonNull(userId, "userId");
        requireNonBlank(deviceId, "deviceId");
        requireNonBlank(refreshTokenHash, "refreshTokenHash");

        Optional<UUID> existing = findActiveSessionIdForUser(userId);
        if (existing.isPresent()) {
            if (!forceLogout) {
                throw new ActiveSessionExistsException(existing.get());
            }
            log.info("Forcing logout of existing session {} for user {}", existing.get(), userId);
            deleteSession(existing.get());
        }

        UUID sessionId = UUID.randomUUID();
        Instant now = Instant.now(clock);

        Map<String, String> session = new HashMap<>();
        session.put(K_USER_ID, userId.toString());
        session.put(K_DEVICE_ID, deviceId);
        session.put(K_REFRESH_HASH, refreshTokenHash);
        if (ipHash != null) {
            session.put(K_IP_HASH, ipHash);
        }
        session.put(K_CREATED, Long.toString(now.toEpochMilli()));
        session.put(K_LAST_SEEN, Long.toString(now.toEpochMilli()));

        String sessionKey = sessionKey(sessionId);
        String userIndexKey = userIndexKey(userId);

        redis.opsForHash().putAll(sessionKey, session);
        redis.expire(sessionKey, sessionTtl);
        redis.opsForSet().add(userIndexKey, sessionId.toString());
        redis.expire(userIndexKey, sessionTtl);

        log.debug("Session created: sessionId={} userId={}", sessionId, userId);
        return sessionId;
    }

    @Override
    public UUID createSession(UUID userId,
                              String deviceId,
                              String refreshTokenHash,
                              String ipHash,
                              boolean forceLogout,
                              String role) {
        boolean strict = role != null && singleDeviceRoles.contains(role);
        if (!strict) {
            return createSession(userId, deviceId, refreshTokenHash, ipHash, forceLogout);
        }
        requireNonNull(userId, "userId");
        requireNonBlank(deviceId, "deviceId");

        // Two phones submitting at the same moment must not both pass the check below.
        String lockKey = LOGIN_LOCK_PREFIX + userId;
        Boolean locked = redis.opsForValue().setIfAbsent(lockKey, "1", Duration.ofSeconds(10));
        if (!Boolean.TRUE.equals(locked)) {
            throw new ActiveSessionExistsException(findActiveSessionIdForUser(userId).orElse(null), false, 5L);
        }
        try {
            Optional<UUID> existingId = findActiveSessionIdForUser(userId);
            if (existingId.isPresent()) {
                Optional<SessionInfo> info = findSession(existingId.get());
                if (info.isPresent()) {
                    SessionInfo s = info.get();
                    boolean sameDevice = s.deviceId().equals(deviceId);
                    Duration idleFor = Duration.between(Instant.ofEpochMilli(s.lastSeenAtEpochMs()), Instant.now(clock));
                    boolean idle = idleFor.compareTo(activeWindow) >= 0;
                    if (!sameDevice && !idle) {
                        long retryAfter = Math.max(1L, activeWindow.minus(idleFor).getSeconds());
                        log.warn("Login blocked: user {} is active on another device (session {}), retry in {}s",
                                userId, s.sessionId(), retryAfter);
                        throw new ActiveSessionExistsException(s.sessionId(), false, retryAfter);
                    }
                    log.info("Replacing session {} for user {} (sameDevice={}, idle={})",
                            s.sessionId(), userId, sameDevice, idle);
                    deleteSession(s.sessionId());
                }
            }
            // Nothing blocks any more; the 'true' only clears a stale index entry, if any.
            return createSession(userId, deviceId, refreshTokenHash, ipHash, true);
        } finally {
            redis.delete(lockKey);
        }
    }

    @Override
    public void rotateRefreshToken(UUID sessionId, String newRefreshTokenHash) {
        requireNonNull(sessionId, "sessionId");
        requireNonBlank(newRefreshTokenHash, "newRefreshTokenHash");

        String key = sessionKey(sessionId);
        if (!Boolean.TRUE.equals(redis.hasKey(key))) {
            throw new IllegalArgumentException("Session not found");
        }
        redis.opsForHash().put(key, K_REFRESH_HASH, newRefreshTokenHash);
        redis.opsForHash().put(key, K_LAST_SEEN,
                Long.toString(Instant.now(clock).toEpochMilli()));
        redis.expire(key, sessionTtl);
        log.debug("Refresh token rotated: sessionId={}", sessionId);
    }

    @Override
    public Optional<SessionInfo> findSession(UUID sessionId) {
        if (sessionId == null) {
            return Optional.empty();
        }
        String key = sessionKey(sessionId);
        Map<Object, Object> raw = redis.opsForHash().entries(key);
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        try {
            UUID userId = UUID.fromString((String) raw.get(K_USER_ID));
            String deviceId = (String) raw.get(K_DEVICE_ID);
            String refreshHash = (String) raw.get(K_REFRESH_HASH);
            String ipHash = (String) raw.get(K_IP_HASH);
            long createdAt = Long.parseLong((String) raw.get(K_CREATED));
            long lastSeen = Long.parseLong((String) raw.get(K_LAST_SEEN));
            return Optional.of(new SessionInfo(
                    sessionId, userId, deviceId, refreshHash, ipHash, createdAt, lastSeen));
        } catch (RuntimeException e) {
            log.warn("Corrupt session record for sessionId={}: {}", sessionId, e.getMessage());
            redis.delete(key);
            return Optional.empty();
        }
    }

    @Override
    public Optional<UUID> findActiveSessionIdForUser(UUID userId) {
        if (userId == null) {
            return Optional.empty();
        }
        Set<String> members = redis.opsForSet().members(userIndexKey(userId));
        if (members == null || members.isEmpty()) {
            return Optional.empty();
        }
        // In practice there is exactly one, but be defensive. If multiple
        // somehow exist (race), return the lexicographically first; caller
        // will force-logout all via deleteSession of the found one. The
        // index set is cleaned on each deleteSession.
        String candidate = members.stream().sorted().findFirst().orElse(null);
        if (candidate == null) {
            return Optional.empty();
        }
        // Verify the session hash still exists (index may be stale).
        try {
            UUID id = UUID.fromString(candidate);
            if (Boolean.TRUE.equals(redis.hasKey(sessionKey(id)))) {
                return Optional.of(id);
            }
            // Stale index entry — clean it up.
            redis.opsForSet().remove(userIndexKey(userId), candidate);
            return Optional.empty();
        } catch (IllegalArgumentException e) {
            redis.opsForSet().remove(userIndexKey(userId), candidate);
            return Optional.empty();
        }
    }

    @Override
    public void touch(UUID sessionId) {
        if (sessionId == null) {
            return;
        }
        try {
            String key = sessionKey(sessionId);
            if (Boolean.TRUE.equals(redis.hasKey(key))) {
                redis.opsForHash().put(key, K_LAST_SEEN,
                        Long.toString(Instant.now(clock).toEpochMilli()));
                redis.expire(key, sessionTtl);
            }
        } catch (RuntimeException e) {
            // Best-effort. Never fail a request because a "touch" failed.
            log.debug("Session touch failed for sessionId={}: {}", sessionId, e.getMessage());
        }
    }

    @Override
    public void deleteSession(UUID sessionId) {
        if (sessionId == null) {
            return;
        }
        String sessionKey = sessionKey(sessionId);
        Optional<SessionInfo> info = findSession(sessionId);
        redis.delete(sessionKey);
        info.ifPresent(i ->
                redis.opsForSet().remove(userIndexKey(i.userId()), sessionId.toString()));
        log.debug("Session deleted: sessionId={}", sessionId);
    }

    @Override
    public void deleteAllSessionsForUser(UUID userId) {
        if (userId == null) {
            return;
        }
        Set<String> members = redis.opsForSet().members(userIndexKey(userId));
        if (members == null || members.isEmpty()) {
            return;
        }
        for (String sid : members) {
            try {
                redis.delete(sessionKey(UUID.fromString(sid)));
            } catch (IllegalArgumentException ignored) {
                // Malformed entry in the index set; ignore. The index set
                // is deleted below, so this entry goes away anyway.
            }
        }
        redis.delete(userIndexKey(userId));
        log.debug("All sessions deleted: userId={} count={}", userId, members.size());
    }

    private static String sessionKey(UUID sessionId) {
        return SESSION_PREFIX + sessionId;
    }

    private static String userIndexKey(UUID userId) {
        return USER_INDEX_PREFIX + userId;
    }

    private static void requireNonNull(Object v, String name) {
        if (v == null) {
            throw new IllegalArgumentException(name + " is required");
        }
    }

    private static void requireNonBlank(String v, String name) {
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
    }
}
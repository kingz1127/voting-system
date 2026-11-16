package com.votingapp.auth.service.impl;

import com.votingapp.auth.config.JwtProperties;
import com.votingapp.auth.dto.LoginRequest;
import com.votingapp.auth.dto.LoginResponse;
import com.votingapp.auth.dto.LogoutRequest;
import com.votingapp.auth.dto.RefreshRequest;
import com.votingapp.auth.dto.RefreshResponse;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.security.JwtService;
import com.votingapp.auth.security.RateLimitBuckets;
import com.votingapp.auth.service.AuthService;
import com.votingapp.auth.service.DeviceSessionService;
import com.votingapp.auth.service.RateLimitService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private static final int REFRESH_TOKEN_BYTES = 32;
    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final java.time.Duration LOCKOUT_DURATION = java.time.Duration.ofMinutes(15);

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final DeviceSessionService sessionService;
    private final JwtProperties jwtProperties;
    private final SecureRandom secureRandom;
    private final Clock clock;
    private final RateLimitService rateLimit;

    public AuthServiceImpl(UserAccountRepository users,
                           PasswordEncoder passwordEncoder,
                           JwtService jwtService,
                           DeviceSessionService sessionService,
                           JwtProperties jwtProperties,
                           SecureRandom secureRandom,
                           Clock clock, RateLimitService rateLimit) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.sessionService = sessionService;
        this.jwtProperties = jwtProperties;
        this.secureRandom = secureRandom;
        this.clock = clock;
        this.rateLimit = rateLimit;
    }

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request) {
        // Rate limit BEFORE the user lookup. Same anti-enumeration rationale
        // as OtpServiceImpl.resendOtp.
        RateLimitBuckets.Bucket bucket = RateLimitBuckets.LOGIN;
        rateLimit.tryAcquireOrThrow(
                bucket.key(request.loginId()),
                bucket.capacity(),
                bucket.refill());

        UserAccount user = users.findByLoginId(request.loginId().trim())
                .or(() -> users.findByEmail(request.loginId().trim().toLowerCase()))
                .or(() -> users.findByAppIdentityNumber(request.loginId().trim()))
                .orElseThrow(AuthFailedException::new);

        if (user.getLockedUntil() != null
                && user.getLockedUntil().isAfter(Instant.now(clock))) {
            throw new AccountLockedException(user.getLockedUntil());
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            recordFailedLogin(user);
            throw new AuthFailedException();
        }

        if (user.getStatus() != UserAccount.AccountStatus.ACTIVE) {
            throw new AccountNotActiveException(user.getStatus().name());
        }

        Instant now = Instant.now(clock);
        user.resetFailedLogins(now);
        users.save(user);

        String refreshToken = generateRefreshToken();
        String refreshHash = sha256Hex(refreshToken);

        // VOTER and SUPER_ADMIN cannot take over another active device (forceLogout is ignored for them).
        UUID sessionId = sessionService.createSession(
                user.getId(),
                request.deviceId(),
                refreshHash,
                null,
                request.forceLogout(),
                user.getRole().name()
        );

        boolean firstLogin = !user.isFirstLoginCompleted();

        String accessToken = jwtService.issueAccessToken(
                user.getId(), user.getRole(), sessionId, firstLogin);

        Instant accessExpiry = now.plus(jwtProperties.accessTokenTtl());

        log.info("Login success: userId={} sessionId={} firstLogin={}",
                user.getId(), sessionId, firstLogin);

        return new LoginResponse(
                accessToken, accessExpiry, refreshToken, sessionId,
                user.getRole(), firstLogin);
    }

    @Override
    @Transactional
    public RefreshResponse refresh(RefreshRequest request) {
        DeviceSessionService.SessionInfo info = sessionService
                .findSession(request.sessionId())
                .orElseThrow(InvalidRefreshTokenException::new);

        if (!info.deviceId().equals(request.deviceId())) {
            log.warn("Refresh rejected: device mismatch for sessionId={}", request.sessionId());
            throw new InvalidRefreshTokenException();
        }

        String submittedHash = sha256Hex(request.refreshToken());
        if (!MessageDigest.isEqual(
                submittedHash.getBytes(StandardCharsets.UTF_8),
                info.refreshTokenHash().getBytes(StandardCharsets.UTF_8))) {
            // A mismatched refresh token on an active session is a strong
            // signal that the token was stolen or that there is a race with
            // another client. Revoke the session and force re-login.
            log.warn("Refresh rejected: hash mismatch for sessionId={} — revoking session",
                    request.sessionId());
            sessionService.deleteSession(request.sessionId());
            throw new InvalidRefreshTokenException();
        }

        String newRefreshToken = generateRefreshToken();
        String newRefreshHash = sha256Hex(newRefreshToken);
        sessionService.rotateRefreshToken(request.sessionId(), newRefreshHash);

        UserAccount user = users.findById(info.userId())
                .orElseThrow(InvalidRefreshTokenException::new);

        boolean firstLogin = !user.isFirstLoginCompleted();
        String accessToken = jwtService.issueAccessToken(
                user.getId(), user.getRole(), request.sessionId(), firstLogin);
        Instant accessExpiry = Instant.now(clock).plus(jwtProperties.accessTokenTtl());

        log.debug("Refresh success: sessionId={}", request.sessionId());

        return new RefreshResponse(accessToken, accessExpiry, newRefreshToken);
    }

    @Override
    public void logout(LogoutRequest request) {
        if (request.sessionId() == null || request.refreshToken() == null) {
            return;
        }
        Optional<DeviceSessionService.SessionInfo> info =
                sessionService.findSession(request.sessionId());
        if (info.isEmpty()) {
            // Already logged out or expired. Idempotent success.
            return;
        }
        String submittedHash = sha256Hex(request.refreshToken());
        if (!MessageDigest.isEqual(
                submittedHash.getBytes(StandardCharsets.UTF_8),
                info.get().refreshTokenHash().getBytes(StandardCharsets.UTF_8))) {
            // Refresh token does not match the session. Could be a client
            // bug, or an attempt to log out another user's session. Log it
            // and refuse silently — no state change.
            log.warn("Logout rejected: refresh hash mismatch for sessionId={}",
                    request.sessionId());
            return;
        }
        sessionService.deleteSession(request.sessionId());
        log.info("Logout: sessionId={}", request.sessionId());
    }

    private void recordFailedLogin(UserAccount user) {
        Instant now = Instant.now(clock);
        user.recordFailedLogin(now);
        if (user.getFailedLoginAttempts() >= MAX_LOGIN_ATTEMPTS) {
            user.lockUntil(now.plus(LOCKOUT_DURATION), now);
            log.warn("Account locked due to too many failed attempts: userId={}", user.getId());
        }
        users.save(user);
    }

    private String generateRefreshToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
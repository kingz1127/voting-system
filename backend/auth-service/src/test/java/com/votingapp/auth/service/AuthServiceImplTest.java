package com.votingapp.auth.service;

import com.votingapp.auth.config.JwtProperties;
import com.votingapp.auth.dto.LoginRequest;
import com.votingapp.auth.dto.LoginResponse;
import com.votingapp.auth.dto.LogoutRequest;
import com.votingapp.auth.dto.RefreshRequest;
import com.votingapp.auth.dto.RefreshResponse;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.security.JwtService;
import com.votingapp.auth.service.impl.AuthServiceImpl;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.lang.reflect.Field;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private UserAccountRepository users;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private DeviceSessionService sessionService;
    private JwtProperties jwtProperties;
    private SecureRandom random;
    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        users = Mockito.mock(UserAccountRepository.class);
        passwordEncoder = new BCryptPasswordEncoder(4);
        jwtService = Mockito.mock(JwtService.class);
        sessionService = Mockito.mock(DeviceSessionService.class);
        jwtProperties = new JwtProperties(
                "0123456789abcdef0123456789abcdef",
                "votingapp-auth",
                Duration.ofMinutes(15),
                Duration.ofDays(7));
        random = new SecureRandom();
        service = new AuthServiceImpl(
                users, passwordEncoder, jwtService, sessionService,
                jwtProperties, random, CLOCK);

        when(jwtService.issueAccessToken(any(), any(), any()))
                .thenReturn("access-token");
    }

    private UserAccount makeUser(String loginId, String plaintextPassword, UserAccount.AccountStatus status) {
        UserAccount u = new UserAccount(
                loginId,
                passwordEncoder.encode(plaintextPassword),
                UserRole.VOTER,
                status,
                null,
                Instant.now(CLOCK));
        setId(u, UUID.randomUUID());
        return u;
    }

    @Test
    void loginRejectsUnknownLogin() {
        when(users.findByLoginId("nobody")).thenReturn(Optional.empty());
        assertThrows(AuthService.AuthFailedException.class,
                () -> service.login(new LoginRequest("nobody", "x", "device-1", false)));
    }

    @Test
    void loginRejectsWrongPassword() {
        UserAccount u = makeUser("user", "correct", UserAccount.AccountStatus.ACTIVE);
        when(users.findByLoginId("user")).thenReturn(Optional.of(u));

        assertThrows(AuthService.AuthFailedException.class,
                () -> service.login(new LoginRequest("user", "wrong", "device-1", false)));
        verify(sessionService, never()).createSession(any(), anyString(), anyString(), any(), eq(false));
    }

    @Test
    void loginRejectsNonActiveAccount() {
        UserAccount u = makeUser("user", "pw", UserAccount.AccountStatus.SUSPENDED);
        when(users.findByLoginId("user")).thenReturn(Optional.of(u));

        assertThrows(AuthService.AccountNotActiveException.class,
                () -> service.login(new LoginRequest("user", "pw", "device-1", false)));
    }

    @Test
    void loginRejectsLockedAccount() {
        UserAccount u = makeUser("user", "pw", UserAccount.AccountStatus.ACTIVE);
        u.lockUntil(Instant.now(CLOCK).plusSeconds(3600), Instant.now(CLOCK));
        when(users.findByLoginId("user")).thenReturn(Optional.of(u));

        assertThrows(AuthService.AccountLockedException.class,
                () -> service.login(new LoginRequest("user", "pw", "device-1", false)));
    }

    @Test
    void loginSucceedsOnValidCredentials() {
        UserAccount u = makeUser("user", "pw", UserAccount.AccountStatus.ACTIVE);
        UUID sessionId = UUID.randomUUID();
        when(users.findByLoginId("user")).thenReturn(Optional.of(u));
        when(sessionService.createSession(any(), anyString(), anyString(), any(), eq(false)))
                .thenReturn(sessionId);

        LoginResponse resp = service.login(new LoginRequest("user", "pw", "device-1", false));

        assertNotNull(resp.accessToken());
        assertNotNull(resp.refreshToken());
        assertNotNull(resp.accessTokenExpiresAt());
        assertNotNull(resp.sessionId());
        assertNotNull(resp.role());
    }

    @Test
    void logoutSucceedsWhenSessionAlreadyGone() {
        // findSession returns empty — logout is idempotent.
        when(sessionService.findSession(any())).thenReturn(Optional.empty());

        // No exception thrown.
        service.logout(new LogoutRequest(UUID.randomUUID(), "refresh-token"));
    }

    @Test
    void refreshRejectsUnknownSession() {
        when(sessionService.findSession(any())).thenReturn(Optional.empty());

        assertThrows(AuthService.InvalidRefreshTokenException.class,
                () -> service.refresh(new RefreshRequest(UUID.randomUUID(), "rt", "device-1")));
    }

    private static void setId(UserAccount u, UUID id) {
        try {
            Field f = UserAccount.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(u, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
    }
}
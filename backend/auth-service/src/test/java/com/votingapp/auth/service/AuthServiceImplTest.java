//package com.votingapp.auth.service;
//
//import com.votingapp.auth.config.JwtProperties;
//import com.votingapp.auth.dto.LoginRequest;
//import com.votingapp.auth.entity.UserAccount;
//import com.votingapp.auth.repository.UserAccountRepository;
//import com.votingapp.auth.security.JwtService;
//import com.votingapp.auth.security.RateLimitBuckets;
//import com.votingapp.auth.service.impl.AuthServiceImpl;
//import com.votingapp.common.enums.UserRole;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.mockito.Mockito;
//import org.springframework.security.crypto.password.PasswordEncoder;
//
//import java.security.SecureRandom;
//import java.time.Clock;
//import java.time.Duration;
//import java.time.Instant;
//import java.time.ZoneOffset;
//import java.util.Optional;
//import java.util.UUID;
//
//import static org.junit.jupiter.api.Assertions.assertThrows;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.ArgumentMatchers.anyBoolean;
//import static org.mockito.ArgumentMatchers.anyLong;
//import static org.mockito.ArgumentMatchers.anyString;
//import static org.mockito.ArgumentMatchers.eq;
//import static org.mockito.Mockito.doNothing;
//import static org.mockito.Mockito.doThrow;
//import static org.mockito.Mockito.never;
//import static org.mockito.Mockito.times;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.when;
//
///**
// * Verifies the login rate-limit behaviour added in PR 3a.
// *
// * <p>The rate limit must fire BEFORE user lookup so that an attacker
// * cannot distinguish valid from invalid login IDs by rate-limiter timing.
// */
//class AuthServiceLoginRateLimitTest {
//
//    private static final Clock CLOCK =
//            Clock.fixed(Instant.parse("2027-06-01T00:00:00Z"), ZoneOffset.UTC);
//
//    private UserAccountRepository users;
//    private PasswordEncoder passwordEncoder;
//    private JwtService jwtService;
//    private DeviceSessionService sessionService;
//    private RateLimitService rateLimit;
//    private AuthServiceImpl service;
//
//    @BeforeEach
//    void setUp() {
//        users = Mockito.mock(UserAccountRepository.class);
//        passwordEncoder = Mockito.mock(PasswordEncoder.class);
//        jwtService = Mockito.mock(JwtService.class);
//        sessionService = Mockito.mock(DeviceSessionService.class);
//        rateLimit = Mockito.mock(RateLimitService.class);
//
//        JwtProperties jwtProps = new JwtProperties(
//                "a".repeat(64), "votingapp-auth",
//                Duration.ofMinutes(15), Duration.ofDays(7));
//
//        // Correct argument order — rateLimit is LAST:
//        service = new AuthServiceImpl(
//                users, passwordEncoder, jwtService, sessionService,
//                jwtProps, new SecureRandom(), CLOCK, rateLimit);
//    }
//
//    @Test
//    void loginRateLimitFiresBeforeUserLookup() {
//        // Rate limiter rejects.
//        doThrow(new RateLimitService.RateLimitExceededException(Duration.ofMinutes(5)))
//                .when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());
//
//        LoginRequest req = new LoginRequest(
//                "attacker-target", "wrong", "device-1", false);
//
//        assertThrows(RateLimitService.RateLimitExceededException.class,
//                () -> service.login(req));
//
//        // User lookup must NOT have happened — the rate limit fired first.
//        verify(users, never()).findByLoginId(anyString());
//    }
//
//    @Test
//    void loginRateLimitIsKeyedByLoginId() {
//        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());
//        when(users.findByLoginId(anyString())).thenReturn(Optional.empty());
//
//        LoginRequest req = new LoginRequest(
//                "specific-user", "wrong", "device-1", false);
//
//        assertThrows(AuthService.AuthFailedException.class,
//                () -> service.login(req));
//
//        verify(rateLimit).tryAcquireOrThrow(
//                eq(RateLimitBuckets.LOGIN.key("specific-user")),
//                eq(RateLimitBuckets.LOGIN.capacity()),
//                eq(RateLimitBuckets.LOGIN.refill()));
//    }
//
//    @Test
//    void successfulLoginDoesNotResetRateLimit() {
//        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());
//
//        UserAccount activeUser = new UserAccount(
//                "good-user", "hash", UserRole.VOTER,
//                UserAccount.AccountStatus.ACTIVE, null, Instant.now(CLOCK));
//        when(users.findByLoginId("good-user")).thenReturn(Optional.of(activeUser));
//        when(passwordEncoder.matches("correct", "hash")).thenReturn(true);
//        when(jwtService.issueAccessToken(any(), any(), any())).thenReturn("token");
//        when(sessionService.createSession(any(), anyString(), anyString(), any(), anyBoolean()))
//                .thenReturn(UUID.randomUUID());
//
//        service.login(new LoginRequest("good-user", "correct", "device-1", false));
//
//        // Rate limit consumed exactly once. There is no reset call on the
//        // interface, so a second acquire would not happen in login.
//        verify(rateLimit, times(1)).tryAcquireOrThrow(anyString(), anyLong(), any());
//        // Lockout counter reset does happen (per UserAccount), so users.save is called.
//        verify(users, times(1)).save(activeUser);
//    }
//}
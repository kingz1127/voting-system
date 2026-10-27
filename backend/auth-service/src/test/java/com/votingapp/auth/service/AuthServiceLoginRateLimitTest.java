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
//import static org.junit.jupiter.api.Assertions.*;
//import static org.mockito.ArgumentMatchers.*;
//import static org.mockito.Mockito.*;
//
///**
// * Verifies that login is rate-limited per loginId and that the rate limit
// * fires before user lookup (anti-enumeration).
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
//        users = mock(UserAccountRepository.class);
//        passwordEncoder = mock(PasswordEncoder.class);
//        jwtService = mock(JwtService.class);
//        sessionService = mock(DeviceSessionService.class);
//        rateLimit = mock(RateLimitService.class);
//
//        JwtProperties jwtProps = new JwtProperties(
//                "a".repeat(64), "votingapp-auth",
//                Duration.ofMinutes(15), Duration.ofDays(7));
//
//        service = new AuthServiceImpl(
//                users, passwordEncoder, jwtService, sessionService,
//                rateLimit, jwtProps, new SecureRandom(), CLOCK);
//    }
//
//    @Test
//    void loginRateLimitFiresBeforeUserLookup() {
//        // Rate limit rejects
//        doThrow(new RateLimitService.RateLimitExceededException(Duration.ofMinutes(5)))
//                .when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());
//
//        LoginRequest req = new LoginRequest(
//                "attacker-target", "wrong", "device-1", false);
//
//        assertThrows(RateLimitService.RateLimitExceededException.class,
//                () -> service.login(req));
//
//        // User lookup must NOT have happened
//        verify(users, never()).findByLoginId(anyString());
//    }
//
//    @Test
//    void loginRateLimitIsKeyedByLoginId() {
//        // Rate limit passes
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
//        // Rate limit passes
//        doNothing().when(rateLimit).tryAcquireOrThrow(anyString(), anyLong(), any());
//
//        UserAccount activeUser = new UserAccount(
//                "good-user", "hash", UserRole.VOTER,
//                UserAccount.AccountStatus.ACTIVE, null, Instant.now(CLOCK));
//        when(users.findByLoginId("good-user")).thenReturn(Optional.of(activeUser));
//        when(passwordEncoder.matches("correct", "hash")).thenReturn(true);
//        when(jwtService.issueAccessToken(any(), any(), any())).thenReturn("token");
//        when(sessionService.createSession(any(), any(), any(), any(), anyBoolean()))
//                .thenReturn(UUID.randomUUID());
//
//        service.login(new LoginRequest("good-user", "correct", "device-1", false));
//
//        // Rate limit was consumed ONCE — no reset call exists on the interface.
//        // This test documents the intent: login does NOT reset the bucket on success.
//        verify(rateLimit, times(1)).tryAcquireOrThrow(anyString(), anyLong(), any());
//        // Password failure record is reset on UserAccount (that's a separate mechanism)
//        verify(users, times(1)).save(activeUser);
//    }
//}
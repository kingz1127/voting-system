package com.votingapp.auth.controller;

import com.votingapp.auth.dto.ChangePasswordRequest;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.security.AuthenticationPrincipal;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ChangePasswordControllerTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-10-27T00:00:00Z"), ZoneOffset.UTC);

    private UserAccountRepository users;
    private PasswordEncoder passwordEncoder;
    private ChangePasswordController controller;

    private UUID userId;
    private UserAccount pendingAdmin;

    @BeforeEach
    void setUp() {
        users = mock(UserAccountRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        controller = new ChangePasswordController(users, passwordEncoder, CLOCK);

        userId = UUID.randomUUID();
        pendingAdmin = new UserAccount(
                "admin@example.com",
                "hashed-temp-password",
                UserRole.ADMIN,
                UserAccount.AccountStatus.PENDING_VERIFICATION,
                null,
                "admin@example.com",
                false,                      // firstLoginCompleted = false
                Instant.now(CLOCK)
        );
        setId(pendingAdmin, userId);

        when(users.findById(userId)).thenReturn(Optional.of(pendingAdmin));
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-new-password");
        when(users.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        // Simulate authenticated principal
        AuthenticationPrincipal principal =
                new AuthenticationPrincipal(userId, UserRole.ADMIN, UUID.randomUUID());
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(
                        principal, null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void successfulChangeClearsFirstLoginAndActivatesAccount() {
        when(passwordEncoder.matches("Temp-abc123", "hashed-temp-password"))
                .thenReturn(true);

        controller.change(new ChangePasswordRequest("Temp-abc123", "MyNewPassword12345"));

        verify(users).saveAndFlush(any(UserAccount.class));
        assertTrue(pendingAdmin.isFirstLoginCompleted());
        assertEquals(UserAccount.AccountStatus.ACTIVE, pendingAdmin.getStatus());
        assertEquals("hashed-new-password", pendingAdmin.getPasswordHash());
    }

    @Test
    void wrongCurrentPasswordRejectsChange() {
        when(passwordEncoder.matches("wrong", "hashed-temp-password"))
                .thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.change(
                        new ChangePasswordRequest("wrong", "MyNewPassword12345")));

        assertEquals(400, ex.getStatusCode().value());
        verify(users, never()).saveAndFlush(any());
        // Account state unchanged
        assertFalse(pendingAdmin.isFirstLoginCompleted());
    }

    @Test
    void userNotFoundRejectsChange() {
        when(users.findById(userId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.change(
                        new ChangePasswordRequest("anything", "MyNewPassword12345")));

        assertEquals(401, ex.getStatusCode().value());
    }

    private static void setId(UserAccount user, UUID id) {
        try {
            var f = UserAccount.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(user, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
    }
}


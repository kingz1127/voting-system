package com.votingapp.auth.config;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class SuperAdminBootstrapSeederTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-06-01T00:00:00Z"), ZoneOffset.UTC);

    private UserAccountRepository users;
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        users = mock(UserAccountRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-pw");
    }

    @Test
    void createsSuperAdminWhenNoneExistsAndEnvVarsSet() {
        when(users.existsByLoginId("superadmin")).thenReturn(false);
        when(users.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        var seeder = new SuperAdminBootstrapSeeder(
                users, passwordEncoder, CLOCK,
                "a-strong-password", "admin@example.com");
        seeder.run(null);

        ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
        verify(users).saveAndFlush(captor.capture());
        UserAccount saved = captor.getValue();
        assertEquals("superadmin", saved.getLoginId());
        assertEquals(UserRole.SUPER_ADMIN, saved.getRole());
        assertEquals("admin@example.com", saved.getEmail());
        assertEquals(UserAccount.AccountStatus.ACTIVE, saved.getStatus());
    }

    @Test
    void doesNothingIfSuperAdminExists() {
        when(users.existsByLoginId("superadmin")).thenReturn(true);

        var seeder = new SuperAdminBootstrapSeeder(
                users, passwordEncoder, CLOCK,
                "a-strong-password", "admin@example.com");
        seeder.run(null);

        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void skipsWhenPasswordUnset() {
        when(users.existsByLoginId("superadmin")).thenReturn(false);

        var seeder = new SuperAdminBootstrapSeeder(
                users, passwordEncoder, CLOCK,
                /* password */ null, "admin@example.com");
        seeder.run(null);

        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void skipsWhenEmailUnset() {
        when(users.existsByLoginId("superadmin")).thenReturn(false);

        var seeder = new SuperAdminBootstrapSeeder(
                users, passwordEncoder, CLOCK,
                "a-strong-password", /* email */ null);
        seeder.run(null);

        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void skipsWhenPasswordTooShort() {
        when(users.existsByLoginId("superadmin")).thenReturn(false);

        var seeder = new SuperAdminBootstrapSeeder(
                users, passwordEncoder, CLOCK,
                "short", "admin@example.com");
        seeder.run(null);

        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void handlesConcurrentCreationGracefully() {
        when(users.existsByLoginId("superadmin")).thenReturn(false);
        when(users.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("unique constraint"));

        var seeder = new SuperAdminBootstrapSeeder(
                users, passwordEncoder, CLOCK,
                "a-strong-password", "admin@example.com");
        // Should not throw
        assertDoesNotThrow(() -> seeder.run(null));
    }
}
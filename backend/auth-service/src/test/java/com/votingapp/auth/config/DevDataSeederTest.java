package com.votingapp.auth.config;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.common.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DevDataSeederTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private UserAccountRepository users;
    private PasswordEncoder encoder;
    private DevDataSeeder seeder;

    @BeforeEach
    void setUp() {
        users = mock(UserAccountRepository.class);
        encoder = new BCryptPasswordEncoder(4); // fast for tests
        seeder = new DevDataSeeder(users, encoder, CLOCK);
    }

    @Test
    void seedsWhenNoSuperAdminExists() {
        when(users.existsByLoginId("superadmin")).thenReturn(false);
        when(users.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

        seeder.run(new DefaultApplicationArguments());

        verify(users, times(1)).save(any(UserAccount.class));
    }

    @Test
    void doesNothingWhenSuperAdminAlreadyExists() {
        when(users.existsByLoginId("superadmin")).thenReturn(true);

        seeder.run(new DefaultApplicationArguments());

        verify(users, never()).save(any(UserAccount.class));
    }

    @Test
    void usesThePasswordEncoderBeanToHashPassword() {
        PasswordEncoder real = new BCryptPasswordEncoder(4);
        DevDataSeeder s = new DevDataSeeder(users, real, CLOCK);
        when(users.existsByLoginId(anyString())).thenReturn(false);
        final UserAccount[] captured = new UserAccount[1];
        when(users.save(any(UserAccount.class))).thenAnswer(inv -> {
            captured[0] = inv.getArgument(0);
            return inv.getArgument(0);
        });

        s.run(new DefaultApplicationArguments());

        UserAccount created = captured[0];
        assertEquals("superadmin", created.getLoginId());
        assertEquals(UserRole.SUPER_ADMIN, created.getRole());
        assertEquals(UserAccount.AccountStatus.ACTIVE, created.getStatus());
        assertTrue(real.matches("admin", created.getPasswordHash()),
                "Stored hash must verify against plaintext 'admin'");
    }
}
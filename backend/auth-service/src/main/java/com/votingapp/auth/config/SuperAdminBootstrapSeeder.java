package com.votingapp.auth.config;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.common.enums.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Creates the initial SUPER_ADMIN account on startup, if:
 *   1. No SUPER_ADMIN exists, and
 *   2. Both SUPER_ADMIN_BOOTSTRAP_PASSWORD and SUPER_ADMIN_EMAIL are set.
 *
 * <p>Replaces DevDataSeeder. The old class (a) hardcoded the password
 * "admin" in source, and (b) ran only in the dev profile, meaning no
 * deployment outside dev could create a Super Admin at all.
 *
 * <p>This seeder runs in every profile. Credentials are read from
 * environment variables, never from source. If the env vars are missing
 * and no SUPER_ADMIN exists, the service logs a loud warning and starts
 * without a Super Admin — all admin endpoints return 403 until one is
 * created out-of-band.
 *
 * <p>Concurrency: two instances starting simultaneously will both try to
 * insert. The unique constraint on login_id ensures only one succeeds.
 * The other catches DataIntegrityViolationException and treats it as
 * "another instance won the race."
 *
 * <p>Idempotent: if a SUPER_ADMIN exists, this does nothing. Never
 * resets the existing Super Admin's password.
 */
@Component
public class SuperAdminBootstrapSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrapSeeder.class);

    private static final String BOOTSTRAP_LOGIN_ID = "superadmin";

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String bootstrapPassword;
    private final String bootstrapEmail;

    public SuperAdminBootstrapSeeder(
            UserAccountRepository users,
            PasswordEncoder passwordEncoder,
            Clock clock,
            @Value("${app.super-admin.bootstrap.password:}") String bootstrapPassword,
            @Value("${app.super-admin.bootstrap.email:}") String bootstrapEmail) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.bootstrapPassword = bootstrapPassword;
        this.bootstrapEmail = bootstrapEmail;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByLoginId(BOOTSTRAP_LOGIN_ID)) {
            log.info("Super Admin already exists; bootstrap seeder skipped.");
            return;
        }

        if (bootstrapPassword == null || bootstrapPassword.isBlank()) {
            log.warn("");
            log.warn("*** NO SUPER_ADMIN EXISTS AND SUPER_ADMIN_BOOTSTRAP_PASSWORD IS UNSET ***");
            log.warn("    Admin endpoints will return 403 until a Super Admin is created.");
            log.warn("    To create one: set SUPER_ADMIN_BOOTSTRAP_PASSWORD and");
            log.warn("    SUPER_ADMIN_EMAIL in .env, then restart auth-service.");
            log.warn("");
            return;
        }
        if (bootstrapEmail == null || bootstrapEmail.isBlank()) {
            log.warn("");
            log.warn("*** SUPER_ADMIN_BOOTSTRAP_PASSWORD IS SET BUT SUPER_ADMIN_EMAIL IS NOT ***");
            log.warn("    Both must be set. Super Admin will not be created.");
            log.warn("    Email is required for account recovery.");
            log.warn("");
            return;
        }
        if (bootstrapPassword.length() < 12) {
            log.warn("");
            log.warn("*** SUPER_ADMIN_BOOTSTRAP_PASSWORD IS TOO SHORT (< 12 chars) ***");
            log.warn("    Super Admin will not be created.");
            log.warn("");
            return;
        }

        Instant now = Instant.now(clock);
        UserAccount superAdmin = new UserAccount(
                BOOTSTRAP_LOGIN_ID,
                passwordEncoder.encode(bootstrapPassword),
                UserRole.SUPER_ADMIN,
                UserAccount.AccountStatus.ACTIVE,
                null,
                bootstrapEmail.trim().toLowerCase(),
                now);

        try {
            users.saveAndFlush(superAdmin);
            log.info("");
            log.info("*** SUPER ADMIN CREATED ***");
            log.info("    loginId : {}", BOOTSTRAP_LOGIN_ID);
            log.info("    email   : {}", bootstrapEmail);
            log.info("    password: (see SUPER_ADMIN_BOOTSTRAP_PASSWORD in .env)");
            log.info("    Change the password after first login.");
            log.info("");
        } catch (DataIntegrityViolationException e) {
            // Another instance created the Super Admin between our
            // existsByLoginId check and our save. That's fine.
            log.info("Super Admin was created concurrently by another instance; no action taken.");
        }
    }
}
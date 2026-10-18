package com.votingapp.auth.config;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.common.enums.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Seeds a Super Admin account on startup, ONLY in the `dev` profile.
 *
 * Why this exists instead of a Flyway migration:
 *
 *   1. It uses the actual PasswordEncoder bean, so the stored hash is
 *      guaranteed to verify against the plaintext "admin".
 *   2. It is gated by Spring's @Profile("dev"), not by file placement. In
 *      any other profile, the class is not registered and cannot run.
 *   3. It is idempotent. If the account already exists, it does nothing.
 *   4. It is one Java class. Remove the class, remove the seeding. No
 *      migration history to rewrite.
 *
 * Credentials (dev only):
 *   login_id:  superadmin
 *   password:  admin
 *
 * NEVER enable this in staging or production. If you need a production
 * Super Admin, provision it through an explicit, audited bootstrap step
 * (Batch 10 covers this).
 */
@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private static final String DEV_SUPER_ADMIN_LOGIN = "superadmin";
    private static final String DEV_SUPER_ADMIN_PASSWORD = "admin";

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public DevDataSeeder(UserAccountRepository users,
                         PasswordEncoder passwordEncoder,
                         Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByLoginId(DEV_SUPER_ADMIN_LOGIN)) {
            log.info("Dev super admin '{}' already exists; skipping seed.",
                    DEV_SUPER_ADMIN_LOGIN);
            return;
        }

        Instant now = Instant.now(clock);
        UserAccount superAdmin = new UserAccount(
                DEV_SUPER_ADMIN_LOGIN,
                passwordEncoder.encode(DEV_SUPER_ADMIN_PASSWORD),
                UserRole.SUPER_ADMIN,
                UserAccount.AccountStatus.ACTIVE,
                null,
                now
        );
        users.save(superAdmin);

        log.warn("");
        log.warn("*** DEV SUPER ADMIN SEEDED ***");
        log.warn("    login_id : {}", DEV_SUPER_ADMIN_LOGIN);
        log.warn("    password : {}", DEV_SUPER_ADMIN_PASSWORD);
        log.warn("    This account exists ONLY because profile 'dev' is active.");
        log.warn("    Do NOT run with this profile anywhere else.");
        log.warn("");
    }
}
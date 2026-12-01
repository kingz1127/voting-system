package com.votingapp.auth.controller;

import com.votingapp.auth.dto.StepUpRequest;
import com.votingapp.auth.dto.StepUpResponse;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import com.votingapp.auth.security.AuthenticationPrincipal;
import com.votingapp.auth.security.RequestContext;
import com.votingapp.common.security.StepUpToken;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Step-up authentication: the caller proves they know their password RIGHT NOW before a dangerous action.
 * Returns a short-lived token bound to (this user, this action, this resource). The password is checked here
 * only, so it never reaches the service that performs the action.
 *
 * Brute-force protection: after 5 wrong passwords in 15 minutes the user is refused (429) until the window passes,
 * so a stolen session cannot be used to guess the password.
 */
@RestController
@RequestMapping(path = "/auth", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Step-up", description = "Re-enter your password to authorise a dangerous action")
public class StepUpController {

    private static final Logger log = LoggerFactory.getLogger(StepUpController.class);
    private static final int MAX_FAILURES = 5;
    private static final Duration FAILURE_WINDOW = Duration.ofMinutes(15);
    /** Actions that exist, and the role they require. */
    private static final Set<String> SUPER_ADMIN_ACTIONS = Set.of(StepUpToken.ACTION_ELECTION_FORCE_CLOSE);

    private final UserAccountRepository users;
    private final PasswordEncoder encoder;
    private final StringRedisTemplate redis;
    private final Clock clock;
    private final String secret;
    private final Duration ttl;

    public StepUpController(UserAccountRepository users,
                            PasswordEncoder encoder,
                            StringRedisTemplate redis,
                            Clock clock,
                            @Value("${app.stepup.secret:}") String secret,
                            @Value("${app.stepup.ttl:PT2M}") Duration ttl) {
        this.users = users;
        this.encoder = encoder;
        this.redis = redis;
        this.clock = clock;
        this.secret = secret;
        this.ttl = ttl;
    }

    @PostMapping(path = "/step-up", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Re-enter your password to authorise a dangerous action (SUPER_ADMIN actions only for now)")
    public StepUpResponse stepUp(@Valid @RequestBody StepUpRequest request) {
        if (secret == null || secret.length() < StepUpToken.MIN_SECRET_LENGTH) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Step-up confirmation is not configured on this server");
        }
        if (!SUPER_ADMIN_ACTIONS.contains(request.action())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown action");
        }
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        UUID userId = caller.userId();

        String failKey = "auth:stepup:fail:" + userId;
        String failed = redis.opsForValue().get(failKey);
        if (failed != null && Integer.parseInt(failed) >= MAX_FAILURES) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many incorrect passwords. Try again in " + FAILURE_WINDOW.toMinutes() + " minutes.");
        }

        // The role comes from the database, never from the request.
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed"));
        if (!"SUPER_ADMIN".equals(user.getRole().name())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only a Super Admin can authorise this action");
        }

        if (!encoder.matches(request.password(), user.getPasswordHash())) {
            Long n = redis.opsForValue().increment(failKey);
            if (n != null && n == 1L) {
                redis.expire(failKey, FAILURE_WINDOW);
            }
            log.warn("Step-up: wrong password for user {} (attempt {} of {})", userId, n, MAX_FAILURES);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Incorrect password");
        }
        redis.delete(failKey);

        Instant now = Instant.now(clock);
        String token = new StepUpToken(secret).issue(userId, request.action(), request.resourceId(), now, ttl);
        log.info("Step-up token issued: user={} action={} resource={}", userId, request.action(), request.resourceId());
        return new StepUpResponse(token, now.plus(ttl));
    }
}

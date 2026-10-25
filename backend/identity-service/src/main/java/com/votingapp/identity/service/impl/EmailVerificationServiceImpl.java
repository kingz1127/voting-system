package com.votingapp.identity.service.impl;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.NotificationRequestedEvent;
import com.votingapp.identity.dto.IdentityEmailVerificationRequest;
import com.votingapp.identity.dto.IdentityEmailVerificationResponse;
import com.votingapp.identity.dto.IdentityEmailResendResponse;
import com.votingapp.identity.entity.EmailVerificationToken;
import com.votingapp.identity.entity.IdentityRegistration;
import com.votingapp.identity.enums.IdentityStatus;
import com.votingapp.identity.repository.EmailVerificationTokenRepository;
import com.votingapp.identity.repository.IdentityRegistrationRepository;
import com.votingapp.identity.service.EmailVerificationService;
import com.votingapp.identity.service.exception.IdentityNotFoundException;
import com.votingapp.identity.service.exception.IdentityNotPendingException;
import com.votingapp.identity.service.exception.OtpAttemptsExceededException;
import com.votingapp.identity.service.exception.OtpExpiredException;
import com.votingapp.identity.service.exception.OtpInvalidException;
import com.votingapp.identity.service.exception.ResendRateLimitExceededException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationServiceImpl.class);

    private static final int OTP_DIGITS = 6;
    private static final int MAX_ATTEMPTS_PER_TOKEN = 5;
    private static final int MAX_ISSUES_PER_HOUR = 3;
    private static final Duration OTP_TTL = Duration.ofMinutes(15);
    private static final Duration RESEND_WINDOW = Duration.ofHours(1);

    private final IdentityRegistrationRepository identities;
    private final EmailVerificationTokenRepository tokens;
    private final KafkaTemplate<String, Object> kafka;
    private final SecureRandom secureRandom;
    private final Clock clock;
    private final Duration otpTtl;

    public EmailVerificationServiceImpl(
            IdentityRegistrationRepository identities,
            EmailVerificationTokenRepository tokens,
            KafkaTemplate<String, Object> kafka,
            SecureRandom secureRandom,
            Clock clock,
            @Value("${app.identity.email-verification.otp-ttl:PT15M}") Duration otpTtl) {
        this.identities = identities;
        this.tokens = tokens;
        this.kafka = kafka;
        this.secureRandom = secureRandom;
        this.clock = clock;
        this.otpTtl = otpTtl;
    }

    @Override
    @Transactional
    public IdentityEmailVerificationResponse verify(IdentityEmailVerificationRequest request) {
        IdentityRegistration identity = identities
                .findByAppIdentityNumber(request.appIdentityNumber().trim())
                .orElseThrow(() -> new IdentityNotFoundException(
                        "No identity found for the given App Identity Number"));

        if (identity.getStatus() != IdentityStatus.PENDING_EMAIL_VERIFICATION) {
            throw new IdentityNotPendingException(
                    "This identity is not pending email verification");
        }

        EmailVerificationToken token = tokens.findActiveForIdentity(identity.getId())
                .orElseThrow(() -> new OtpExpiredException(
                        "No active verification code. Request a new one."));

        Instant now = Instant.now(clock);
        if (token.isExpired(now)) {
            token.consume(now);  // Mark as consumed so a new one can be issued
            tokens.save(token);
            throw new OtpExpiredException("Verification code has expired");
        }

        String submittedHash = sha256Hex(request.otp().trim());
        if (!MessageDigest.isEqual(
                submittedHash.getBytes(StandardCharsets.UTF_8),
                token.getTokenHash().getBytes(StandardCharsets.UTF_8))) {

            token.incrementAttempts();
            identity.recordFailedVerificationAttempt(now);

            if (token.getAttempts() >= MAX_ATTEMPTS_PER_TOKEN) {
                token.consume(now);
                tokens.save(token);
                identities.save(identity);
                log.warn("Verification attempts exceeded: identityId={}", identity.getId());
                throw new OtpAttemptsExceededException(
                        "Too many incorrect attempts. Request a new code.");
            }

            tokens.save(token);
            identities.save(identity);
            throw new OtpInvalidException("Verification code is incorrect");
        }

        // Success
        token.consume(now);
        tokens.save(token);
        identity.markEmailVerified(now);
        identity.resetVerificationAttempts(now);
        IdentityRegistration saved = identities.save(identity);

        log.info("Email verified: identityId={} appIdentityNumber={}",
                saved.getId(), saved.getAppIdentityNumber());

        // Publish identity.issued event so voter-service can proceed.
        publishIdentityIssued(saved, "email-verified");

        return new IdentityEmailVerificationResponse(
                saved.getId(),
                saved.getAppIdentityNumber(),
                saved.getStatus().name(),
                saved.getEmailVerifiedAt()
        );
    }

    @Override
    @Transactional
    public IdentityEmailResendResponse resend(UUID identityId, String correlationId) {
        // Find identity. If not found, return success anyway (anti-enumeration).
        var opt = identities.findById(identityId);
        if (opt.isEmpty()) {
            log.info("Email verification resend: identity not found (no action), correlationId={}",
                    correlationId);
            return new IdentityEmailResendResponse(
                    "If the identity exists and is pending email verification, "
                            + "a new code has been sent.");
        }
        IdentityRegistration identity = opt.get();

        if (identity.getStatus() != IdentityStatus.PENDING_EMAIL_VERIFICATION) {
            // Not pending — no action, but return success.
            log.info("Email verification resend: identity {} not pending, no action",
                    identityId);
            return new IdentityEmailResendResponse(
                    "If the identity exists and is pending email verification, "
                            + "a new code has been sent.");
        }

        Instant now = Instant.now(clock);
        long recentIssues = tokens.countRecentIssues(identityId, now.minus(RESEND_WINDOW));
        if (recentIssues >= MAX_ISSUES_PER_HOUR) {
            throw new ResendRateLimitExceededException(
                    "Too many resend requests. Try again later.");
        }

        // Consume any active token, then issue a new one.
        tokens.findActiveForIdentity(identityId).ifPresent(t -> {
            t.consume(now);
            tokens.save(t);
        });

        String otp = generateOtp();
        String hash = sha256Hex(otp);
        EmailVerificationToken newToken = new EmailVerificationToken(
                identity, hash, now.plus(otpTtl), now);
        tokens.save(newToken);
        identity.resetVerificationAttempts(now);
        identities.save(identity);

        publishVerificationOtp(identity, otp, correlationId);

        log.info("Email verification resent: identityId={} correlationId={}",
                identityId, correlationId);
        return new IdentityEmailResendResponse(
                "If the identity exists and is pending email verification, "
                        + "a new code has been sent.");
    }

    /**
     * Issues a fresh OTP for a newly-registered identity. Called by
     * IdentityRegistrationServiceImpl after saving.
     */
    @Transactional
    public void issueInitialOtp(IdentityRegistration identity, String correlationId) {
        Instant now = Instant.now(clock);
        String otp = generateOtp();
        String hash = sha256Hex(otp);
        EmailVerificationToken token = new EmailVerificationToken(
                identity, hash, now.plus(otpTtl), now);
        tokens.save(token);

        publishVerificationOtp(identity, otp, correlationId);
    }

    private void publishVerificationOtp(IdentityRegistration identity,
                                        String otp,
                                        String correlationId) {
        // NOTE (Scope C): the OTP is placed in templateData, which travels
        // through Kafka. This is a documented limitation of Scope B. The
        // Scope C fix is to replace `otp` with a `verificationRef` UUID and
        // have notification-service call back to fetch the OTP at send time.
        NotificationRequestedEvent event = new NotificationRequestedEvent(
                UUID.randomUUID(),
                identity.getEmail(),
                "OTP",
                "EMAIL",
                Map.of(
                        "otp", otp,
                        "expiryMinutes", String.valueOf(otpTtl.toMinutes())
                ),
                Instant.now(clock)
        );
        kafka.send(KafkaTopics.NOTIFICATION_REQUESTED, identity.getId().toString(), event);
    }

    private void publishIdentityIssued(IdentityRegistration identity, String trigger) {
        // IdentityIssuedEvent: Voter-service consumes this to move the voter
        // application forward. See voter-service event consumer.
        //
        // This event should NOT be published at registration — only after
        // email is verified. This is the trigger for downstream services to
        // consider the identity usable.
        //
        // The event contract is IdentityIssuedEvent (see votingapp-common).
        // If it does not exist in the shared module, PR 2 will add it.
        //
        // For now, we log the intent and rely on the ACTIVE-state check
        // being enforced at /identity/verify. A follow-up PR will wire the
        // event into voter-service's consumer.
        log.info("Identity issued (trigger={}): identityId={} appIdentityNumber={}",
                trigger, identity.getId(), identity.getAppIdentityNumber());
    }

    private String generateOtp() {
        int max = (int) Math.pow(10, OTP_DIGITS);
        int n = secureRandom.nextInt(max);
        return String.format("%0" + OTP_DIGITS + "d", n);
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
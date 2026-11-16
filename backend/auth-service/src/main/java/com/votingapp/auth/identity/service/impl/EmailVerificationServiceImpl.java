package com.votingapp.auth.identity.service.impl;

import com.votingapp.auth.identity.dto.IdentityEmailResendResponse;
import com.votingapp.auth.identity.dto.IdentityEmailVerificationRequest;
import com.votingapp.auth.identity.dto.IdentityEmailVerificationResponse;
import com.votingapp.auth.identity.entity.EmailVerificationToken;
import com.votingapp.auth.identity.entity.IdentityRegistration;
import com.votingapp.auth.identity.enums.IdentityStatus;
import com.votingapp.auth.identity.repository.EmailVerificationTokenRepository;
import com.votingapp.auth.identity.repository.IdentityRegistrationRepository;
import com.votingapp.auth.identity.service.EmailVerificationService;
import com.votingapp.auth.identity.exception.IdentityNotFoundException;
import com.votingapp.auth.identity.exception.IdentityNotPendingException;
import com.votingapp.auth.identity.exception.OtpAttemptsExceededException;
import com.votingapp.auth.identity.exception.OtpExpiredException;
import com.votingapp.auth.identity.exception.OtpInvalidException;
import com.votingapp.auth.identity.exception.ResendRateLimitExceededException;
import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.IdentityIssuedEvent;
import com.votingapp.common.events.NotificationRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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
    private static final Duration RESEND_WINDOW = Duration.ofHours(1);

    private final IdentityRegistrationRepository identities;
    private final EmailVerificationTokenRepository tokens;
    private final KafkaTemplate<String, Object> kafka;
    private final SecureRandom secureRandom;
    private final Clock clock;
    private final Duration otpTtl;
    private final boolean devLogOtp;

    public EmailVerificationServiceImpl(IdentityRegistrationRepository identities,
                                        EmailVerificationTokenRepository tokens,
                                        KafkaTemplate<String, Object> kafka,
                                        SecureRandom secureRandom,
                                        Clock clock,
                                        @Value("${app.identity.email-verification.otp-ttl:PT15M}") Duration otpTtl,
                                        @Value("${app.identity.email-verification.dev-log-otp:false}") boolean devLogOtp) {
        this.identities = identities;
        this.tokens = tokens;
        this.kafka = kafka;
        this.secureRandom = secureRandom;
        this.clock = clock;
        this.otpTtl = otpTtl;
        this.devLogOtp = devLogOtp;
    }

    @Override
    @Transactional
    public IdentityEmailVerificationResponse verify(IdentityEmailVerificationRequest request) {
        IdentityRegistration identity = identities.findByAppIdentityNumber(request.appIdentityNumber().trim())
                .orElseThrow(() -> new IdentityNotFoundException("No identity found for App Identity Number"));

        if (identity.getStatus() != IdentityStatus.PENDING_EMAIL_VERIFICATION) {
            throw new IdentityNotPendingException("This identity is not pending email verification");
        }

        EmailVerificationToken token = tokens.findActiveForIdentity(identity.getId())
                .orElseThrow(() -> new OtpExpiredException("No active verification code. Request a new one."));

        Instant now = Instant.now(clock);
        if (token.isExpired(now)) {
            token.consume(now);
            tokens.save(token);
            throw new OtpExpiredException("Verification code has expired");
        }

        String submittedHash = sha256Hex(request.otp().trim());
        if (!MessageDigest.isEqual(submittedHash.getBytes(StandardCharsets.UTF_8), token.getTokenHash().getBytes(StandardCharsets.UTF_8))) {
            token.incrementAttempts();
            identity.recordFailedVerificationAttempt(now);
            tokens.save(token);
            identities.save(identity);
            throw new IllegalArgumentException("Verification code is incorrect");
        }

        token.consume(now);
        tokens.save(token);
        identity.markEmailVerified(now);
        identity.resetVerificationAttempts(now);
        IdentityRegistration saved = identities.save(identity);

        publishIdentityIssued(saved, "email-verified");

        return new IdentityEmailVerificationResponse(saved.getId(), saved.getAppIdentityNumber(), saved.getStatus().name(), saved.getEmailVerifiedAt());
    }

    @Override
    @Transactional
    public IdentityEmailResendResponse resend(UUID identityId, String correlationId) {
        var opt = identities.findById(identityId);
        if (opt.isEmpty() || opt.get().getStatus() != IdentityStatus.PENDING_EMAIL_VERIFICATION) {
            return new IdentityEmailResendResponse("If the identity exists and is pending email verification, a code has been sent.");
        }
        IdentityRegistration identity = opt.get();
        Instant now = Instant.now(clock);

        tokens.findActiveForIdentity(identityId).ifPresent(t -> {
            t.consume(now);
            tokens.save(t);
        });

        String otp = generateOtp();
        tokens.save(new EmailVerificationToken(identity, sha256Hex(otp), now.plus(otpTtl), now));
        publishVerificationOtp(identity, otp);

        return new IdentityEmailResendResponse("If the identity exists and is pending email verification, a code has been sent.");
    }

    @Override
    @Transactional
    public void issueInitialOtp(IdentityRegistration identity, String correlationId) {
        Instant now = Instant.now(clock);
        String otp = generateOtp();
        tokens.save(new EmailVerificationToken(identity, sha256Hex(otp), now.plus(otpTtl), now));
        publishVerificationOtp(identity, otp);
    }

    private void publishVerificationOtp(IdentityRegistration identity, String otp) {
        if (devLogOtp) {
            log.warn("DEV ONLY - identity email OTP for {}: {}", identity.getEmail(), otp);
        }
        NotificationRequestedEvent event = new NotificationRequestedEvent(
                UUID.randomUUID(), identity.getEmail(), "OTP", "EMAIL",
                Map.of("otp", otp, "expiryMinutes", String.valueOf(otpTtl.toMinutes())),
                Instant.now(clock)
        );
        sendAfterCommit(KafkaTopics.NOTIFICATION_REQUESTED, identity.getId().toString(), event);
    }

    private void publishIdentityIssued(IdentityRegistration identity, String trigger) {
        IdentityIssuedEvent event = new IdentityIssuedEvent(identity.getId(), identity.getAppIdentityNumber(), trigger, Instant.now(clock));
        sendAfterCommit(KafkaTopics.IDENTITY_ISSUED, identity.getId().toString(), event);
    }

    /**
     * Sends only after the DB transaction commits, so we never email an OTP
     * for a registration that was rolled back (e.g. DB timeout). Kafka
     * failures are logged and do not fail the API call.
     */
    private void sendAfterCommit(String topic, String key, Object payload) {
        Runnable send = () -> {
            try {
                kafka.send(topic, key, payload);
            } catch (Exception e) {
                log.error("Failed to publish to Kafka topic={} key={}", topic, key, e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }

    private String generateOtp() {
        return String.format("%06d", secureRandom.nextInt(1000000));
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
package com.votingapp.identity.service;

import com.votingapp.identity.entity.EmailVerificationToken;
import com.votingapp.identity.entity.IdentityRegistration;
import com.votingapp.identity.enums.IdentityStatus;
import com.votingapp.identity.repository.EmailVerificationTokenRepository;
import com.votingapp.identity.repository.IdentityRegistrationRepository;
import com.votingapp.identity.service.exception.*;
import com.votingapp.identity.service.impl.EmailVerificationServiceImpl;
import com.votingapp.common.enums.NigerianState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.kafka.core.KafkaTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.*;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class EmailVerificationServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-06-01T00:00:00Z"), ZoneOffset.UTC);
    private static final Duration TTL = Duration.ofMinutes(15);

    private IdentityRegistrationRepository identities;
    private EmailVerificationTokenRepository tokens;
    private EmailVerificationServiceImpl service;

    private IdentityRegistration pending;
    private String otp;
    private String otpHash;

    @BeforeEach
    void setUp() throws Exception {
        identities = Mockito.mock(IdentityRegistrationRepository.class);
        tokens = Mockito.mock(EmailVerificationTokenRepository.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, Object> kafka = Mockito.mock(KafkaTemplate.class);
        service = new EmailVerificationServiceImpl(
                identities, tokens, kafka, new SecureRandom(), CLOCK, TTL);

        pending = new IdentityRegistration(
                "Ada Nwosu", LocalDate.of(1990, 5, 10),
                NigerianState.LAGOS, "Ikeja", NigerianState.LAGOS,
                "ada@example.com", "selfie://x", Instant.now(CLOCK));
        setIdentityId(pending, UUID.randomUUID());
        pending.issueIdentityNumber("AIN-ABC12345", Instant.now(CLOCK));

        otp = "123456";
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest(otp.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", b));
        otpHash = sb.toString();

        when(identities.findByAppIdentityNumber("AIN-ABC12345"))
                .thenReturn(Optional.of(pending));
        when(identities.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tokens.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void validOtpTransitionsToEmailVerified() {
        EmailVerificationToken token = new EmailVerificationToken(
                pending, otpHash, Instant.now(CLOCK).plus(TTL), Instant.now(CLOCK));
        when(tokens.findActiveForIdentity(any())).thenReturn(Optional.of(token));

        var response = service.verify(new com.votingapp.identity.dto.IdentityEmailVerificationRequest(
                "AIN-ABC12345", otp));

        assertEquals("EMAIL_VERIFIED", response.status());
        assertNotNull(response.emailVerifiedAt());
    }

    @Test
    void wrongOtpIncrementsAttemptsAndThrows() {
        EmailVerificationToken token = new EmailVerificationToken(
                pending, otpHash, Instant.now(CLOCK).plus(TTL), Instant.now(CLOCK));
        when(tokens.findActiveForIdentity(any())).thenReturn(Optional.of(token));

        assertThrows(OtpInvalidException.class, () ->
                service.verify(new com.votingapp.identity.dto.IdentityEmailVerificationRequest(
                        "AIN-ABC12345", "000000")));

        assertEquals(1, token.getAttempts());
    }

    @Test
    void fifthWrongAttemptInvalidatesToken() {
        EmailVerificationToken token = new EmailVerificationToken(
                pending, otpHash, Instant.now(CLOCK).plus(TTL), Instant.now(CLOCK));
        token.incrementAttempts();
        token.incrementAttempts();
        token.incrementAttempts();
        token.incrementAttempts();
        when(tokens.findActiveForIdentity(any())).thenReturn(Optional.of(token));

        assertThrows(OtpAttemptsExceededException.class, () ->
                service.verify(new com.votingapp.identity.dto.IdentityEmailVerificationRequest(
                        "AIN-ABC12345", "000000")));
        assertTrue(token.isConsumed());
    }

    @Test
    void expiredTokenThrowsAndConsumes() {
        EmailVerificationToken token = new EmailVerificationToken(
                pending, otpHash, Instant.now(CLOCK).minusSeconds(1), Instant.now(CLOCK).minus(Duration.ofMinutes(20)));
        when(tokens.findActiveForIdentity(any())).thenReturn(Optional.of(token));

        assertThrows(OtpExpiredException.class, () ->
                service.verify(new com.votingapp.identity.dto.IdentityEmailVerificationRequest(
                        "AIN-ABC12345", otp)));
        assertTrue(token.isConsumed());
    }

    @Test
    void nonPendingIdentityRejectsVerification() {
        setIdentityStatus(pending, IdentityStatus.EMAIL_VERIFIED);
        assertThrows(IdentityNotPendingException.class, () ->
                service.verify(new com.votingapp.identity.dto.IdentityEmailVerificationRequest(
                        "AIN-ABC12345", otp)));
    }

    @Test
    void unknownIdentityNotFound() {
        when(identities.findByAppIdentityNumber("AIN-NOPE")).thenReturn(Optional.empty());
        assertThrows(IdentityNotFoundException.class, () ->
                service.verify(new com.votingapp.identity.dto.IdentityEmailVerificationRequest(
                        "AIN-NOPE", otp)));
    }

    // Reflection helpers (production code never does this)
    private static void setIdentityId(IdentityRegistration r, UUID id) {
        try {
            var f = IdentityRegistration.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(r, id);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    private static void setIdentityStatus(IdentityRegistration r, IdentityStatus s) {
        try {
            var f = IdentityRegistration.class.getDeclaredField("status");
            f.setAccessible(true);
            f.set(r, s);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
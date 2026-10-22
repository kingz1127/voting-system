package com.votingapp.notification.service;

import com.votingapp.common.events.NotificationRequestedEvent;
import com.votingapp.notification.entity.NotificationLog;
import com.votingapp.notification.repository.NotificationLogRepository;
import com.votingapp.notification.service.impl.NotificationDispatcherImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationDispatcherTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-06-01T00:00:00Z"), ZoneOffset.UTC);

    private EmailProvider emailProvider;
    private SmsProvider smsProvider;
    private NotificationLogRepository repository;
    private NotificationDispatcherImpl dispatcher;

    @BeforeEach
    void setUp() {
        emailProvider = Mockito.mock(EmailProvider.class);
        smsProvider = Mockito.mock(SmsProvider.class);
        repository = Mockito.mock(NotificationLogRepository.class);
        when(repository.saveAndFlush(any(NotificationLog.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        dispatcher = new NotificationDispatcherImpl(
                emailProvider, smsProvider, repository, CLOCK);
    }

    @Test
    void dispatchesEmailWithOtpBody() {
        var event = new NotificationRequestedEvent(
                UUID.randomUUID(), "user@example.com",
                "OTP", "EMAIL",
                Map.of("otp", "123456"),
                Instant.now(CLOCK));

        assertDoesNotThrow(() -> dispatcher.dispatch(event));

        verify(emailProvider).send(
                eq("user@example.com"),
                eq("Your One-Time Password"),
                eq("Your OTP is: 123456"));
    }

    @Test
    void dispatchSmsFailsGracefully() {
        var event = new NotificationRequestedEvent(
                UUID.randomUUID(), "+2348012345678",
                "OTP", "SMS",
                Map.of("otp", "654321"),
                Instant.now(CLOCK));

        assertDoesNotThrow(() -> dispatcher.dispatch(event));

        verify(smsProvider).send(
                eq("+2348012345678"),
                eq("Your OTP is: 654321"));
    }

    @Test
    void invalidTypeIsSkipped() {
        var event = new NotificationRequestedEvent(
                UUID.randomUUID(), "user@example.com",
                "NOT_A_REAL_TYPE", "EMAIL",
                Map.of(), Instant.now(CLOCK));

        assertDoesNotThrow(() -> dispatcher.dispatch(event));

        // No provider is called
        verify(emailProvider, Mockito.never()).send(anyString(), anyString(), anyString());
    }
}
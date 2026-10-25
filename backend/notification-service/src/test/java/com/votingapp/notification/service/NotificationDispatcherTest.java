package com.votingapp.notification.service;

import com.votingapp.common.events.NotificationRequestedEvent;
import com.votingapp.notification.entity.NotificationLog;
import com.votingapp.notification.enums.NotificationStatus;
import com.votingapp.notification.repository.NotificationLogRepository;
import com.votingapp.notification.service.impl.NotificationDispatcherImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class NotificationDispatcherTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-06-01T00:00:00Z"), ZoneOffset.UTC);

    private EmailProvider emailProvider;
    private TemplateRenderer templateRenderer;
    private NotificationLogRepository repository;
    private NotificationDispatcherImpl dispatcher;

    @BeforeEach
    void setUp() {
        emailProvider = mock(EmailProvider.class);
        templateRenderer = mock(TemplateRenderer.class);
        repository = mock(NotificationLogRepository.class);
        when(repository.findById(any(UUID.class))).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(NotificationLog.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(templateRenderer.render(anyString(), any()))
                .thenReturn(new TemplateRenderer.Rendered("<p>html</p>", "text", "Subject"));

        dispatcher = new NotificationDispatcherImpl(
                emailProvider, mock(SmsProvider.class), templateRenderer,
                repository, CLOCK, /* failFast */ true);
    }

    @Test
    void dispatchesEmailSuccessfully() {
        var event = new NotificationRequestedEvent(
                UUID.randomUUID(), "user@example.com", "OTP", "EMAIL",
                Map.of("otp", "123456"), Instant.now(CLOCK));

        assertDoesNotThrow(() -> dispatcher.dispatch(event));
        verify(emailProvider).send(eq("user@example.com"), eq("Subject"), eq("text"));
    }

    @Test
    void transientFailureThrowsWhenFailFastIsTrue() {
        doThrow(new EmailProvider.EmailDeliveryException(
                "timeout", new RuntimeException(), EmailProvider.FailureCategory.TRANSIENT))
                .when(emailProvider).send(anyString(), anyString(), anyString());

        var event = new NotificationRequestedEvent(
                UUID.randomUUID(), "user@example.com", "OTP", "EMAIL",
                Map.of("otp", "123456"), Instant.now(CLOCK));

        assertThrows(EmailProvider.EmailDeliveryException.class,
                () -> dispatcher.dispatch(event));
    }

    @Test
    void permanentFailureRecordedAndNotThrown() {
        doThrow(new EmailProvider.EmailDeliveryException(
                "bad sender", new RuntimeException(), EmailProvider.FailureCategory.PERMANENT))
                .when(emailProvider).send(anyString(), anyString(), anyString());

        var event = new NotificationRequestedEvent(
                UUID.randomUUID(), "user@example.com", "OTP", "EMAIL",
                Map.of("otp", "123456"), Instant.now(CLOCK));

        assertDoesNotThrow(() -> dispatcher.dispatch(event));

        // The log entry should be marked FAILED and persisted
        verify(repository, atLeast(2)).saveAndFlush(any(NotificationLog.class));
    }

    @Test
    void duplicateEventWithTerminalStatusIsSkipped() {
        NotificationLog terminal = new NotificationLog(
                "user@example.com", com.votingapp.notification.enums.NotificationType.OTP,
                com.votingapp.notification.enums.NotificationChannel.EMAIL, 5, Instant.now(CLOCK));
        terminal.markProcessing(Instant.now(CLOCK));
        terminal.markAcceptedByProvider(null, Instant.now(CLOCK));

        UUID requestId = UUID.randomUUID();
        when(repository.findById(requestId)).thenReturn(Optional.of(terminal));

        var event = new NotificationRequestedEvent(
                requestId, "user@example.com", "OTP", "EMAIL",
                Map.of("otp", "123456"), Instant.now(CLOCK));

        dispatcher.dispatch(event);

        // Provider should NOT be called
        verify(emailProvider, never()).send(anyString(), anyString(), anyString());
    }
}
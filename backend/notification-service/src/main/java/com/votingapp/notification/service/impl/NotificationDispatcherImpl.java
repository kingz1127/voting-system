package com.votingapp.notification.service.impl;

import com.votingapp.common.events.NotificationRequestedEvent;
import com.votingapp.notification.entity.NotificationLog;
import com.votingapp.notification.enums.NotificationChannel;
import com.votingapp.notification.enums.NotificationType;
import com.votingapp.notification.repository.NotificationLogRepository;
import com.votingapp.notification.service.EmailProvider;
import com.votingapp.notification.service.NotificationDispatcher;
import com.votingapp.notification.service.SmsProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class NotificationDispatcherImpl implements NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcherImpl.class);

    private final EmailProvider emailProvider;
    private final SmsProvider smsProvider;
    private final NotificationLogRepository repository;
    private final Clock clock;

    public NotificationDispatcherImpl(EmailProvider emailProvider,
                                      SmsProvider smsProvider,
                                      NotificationLogRepository repository,
                                      Clock clock) {
        this.emailProvider = emailProvider;
        this.smsProvider = smsProvider;
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void dispatch(NotificationRequestedEvent event) {
        NotificationType type;
        NotificationChannel channel;
        try {
            type = NotificationType.valueOf(event.type());
            channel = NotificationChannel.valueOf(event.channel());
        } catch (IllegalArgumentException e) {
            log.warn("Invalid notification type/channel in event {}: type={} channel={}",
                    event.requestId(), event.type(), event.channel());
            return;
        }

        Instant now = Instant.now(clock);
        NotificationLog entry = repository.saveAndFlush(
                new NotificationLog(event.recipient(), type, channel, now));

        try {
            switch (channel) {
                case EMAIL -> dispatchEmail(event, type);
                case SMS -> dispatchSms(event, type);
            }
            entry.markSent(Instant.now(clock));
            repository.saveAndFlush(entry);
        } catch (RuntimeException e) {
            log.error("Notification dispatch failed: id={} type={} channel={} error={}",
                    entry.getId(), type, channel, e.getMessage());
            entry.markFailed(truncate(e.getMessage()), Instant.now(clock));
            repository.saveAndFlush(entry);
            // Do not re-throw. The failure is recorded in the log table.
            // Kafka offset is committed by the consumer after return.
        }
    }

    private void dispatchEmail(NotificationRequestedEvent event, NotificationType type) {
        String subject = subjectFor(type);
        String body = bodyFor(type, event);
        emailProvider.send(event.recipient(), subject, body);
    }

    private void dispatchSms(NotificationRequestedEvent event, NotificationType type) {
        String body = bodyFor(type, event);
        smsProvider.send(event.recipient(), body);
    }

    private static String subjectFor(NotificationType type) {
        return switch (type) {
            case OTP -> "Your One-Time Password";
            case IDENTITY_NUMBER_ISSUED -> "Your App Identity Number";
            case VOTER_ID_ISSUED -> "Your Voter ID";
            case RECOVERY_ALERT -> "Account Recovery Requested";
            case RESULT_ANNOUNCEMENT -> "Election Results Published";
        };
    }

    private static String bodyFor(NotificationType type, NotificationRequestedEvent event) {
        return switch (type) {
            case OTP -> "Your OTP is: " + event.templateData().getOrDefault("otp", "???");
            case IDENTITY_NUMBER_ISSUED ->
                    "Your App Identity Number is: " +
                            event.templateData().getOrDefault("appIdentityNumber", "???");
            case VOTER_ID_ISSUED ->
                    "Your Voter ID is: " + event.templateData().getOrDefault("voterId", "???");
            case RECOVERY_ALERT -> "An account recovery was requested. " +
                    "If this was not you, contact support.";
            case RESULT_ANNOUNCEMENT -> "Election results are now available.";
        };
    }

    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() > 500 ? s.substring(0, 500) : s;
    }
}
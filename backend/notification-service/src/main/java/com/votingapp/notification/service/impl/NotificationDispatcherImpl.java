package com.votingapp.notification.service.impl;

import com.votingapp.common.events.NotificationRequestedEvent;
import com.votingapp.notification.entity.NotificationLog;
import com.votingapp.notification.enums.NotificationChannel;
import com.votingapp.notification.enums.NotificationStatus;
import com.votingapp.notification.enums.NotificationType;
import com.votingapp.notification.repository.NotificationLogRepository;
import com.votingapp.notification.service.EmailProvider;
import com.votingapp.notification.service.EmailProvider.FailureCategory;
import com.votingapp.notification.service.NotificationDispatcher;
import com.votingapp.notification.service.SmsProvider;
import com.votingapp.notification.service.TemplateRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Dispatches notifications from `notification.requested` events.
 *
 * <p>Idempotency: {@code NotificationLog.id = event.requestId()}. A duplicate
 * delivery with the same requestId and status ACCEPTED_BY_PROVIDER is a no-op.
 *
 * <p>Failure handling:
 * <ul>
 *   <li>TRANSIENT failure and failFast=true: throw. The transaction rolls
 *       back, no state is persisted, Kafka retries via DefaultErrorHandler.
 *       After max attempts, the event goes to &lt;topic&gt;.DLT.</li>
 *   <li>TRANSIENT failure and failFast=false: record FAILED, do not throw,
 *       Kafka acks. No retry.</li>
 *   <li>PERMANENT failure: record FAILED, do not throw, Kafka acks. No retry.</li>
 * </ul>
 *
 * <p>NOT in scope for Scope B: automatic reissue of OTPs on delivery failure.
 * The user is expected to use {@code POST /auth/otp/resend} to request a new
 * code, which triggers a fresh notification.requested event.
 */
@Service
public class NotificationDispatcherImpl implements NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcherImpl.class);
    private static final int DEFAULT_MAX_ATTEMPTS = 5;

    private final EmailProvider emailProvider;
    private final SmsProvider smsProvider;
    private final TemplateRenderer templateRenderer;
    private final NotificationLogRepository repository;
    private final Clock clock;
    private final boolean failFast;

    public NotificationDispatcherImpl(EmailProvider emailProvider,
                                      SmsProvider smsProvider,
                                      TemplateRenderer templateRenderer,
                                      NotificationLogRepository repository,
                                      Clock clock,
                                      @Value("${app.email.dispatch.fail-on-error:true}") boolean failFast) {
        this.emailProvider = emailProvider;
        this.smsProvider = smsProvider;
        this.templateRenderer = templateRenderer;
        this.repository = repository;
        this.clock = clock;
        this.failFast = failFast;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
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

        // Idempotency check
        Optional<NotificationLog> existing = repository.findById(event.requestId());
        if (existing.isPresent()) {
            NotificationStatus status = existing.get().getStatus();
            if (status == NotificationStatus.ACCEPTED_BY_PROVIDER
                    || status == NotificationStatus.DELIVERED
                    || status == NotificationStatus.BOUNCED) {
                log.debug("Notification {} already terminal (status={}); skipping",
                        event.requestId(), status);
                return;
            }
            // Retry or first attempt: proceed.
        }

        Instant now = Instant.now(clock);
        NotificationLog entry = existing.orElseGet(() -> {
            NotificationLog fresh = new NotificationLog(event.recipient(), type, channel,
                    DEFAULT_MAX_ATTEMPTS, now);
            fresh.setId(event.requestId());
            return fresh;
        });
        entry.markProcessing(now);
        repository.saveAndFlush(entry);

        try {
            switch (channel) {
                case EMAIL -> dispatchEmail(event, type);
                case SMS -> dispatchSms(event, type);
            }
            entry.markAcceptedByProvider(null, Instant.now(clock));
            repository.saveAndFlush(entry);
            log.info("Notification {} dispatched (type={} channel={})",
                    event.requestId(), type, channel);

        } catch (EmailProvider.EmailDeliveryException e) {
            handleFailure(entry, e.getFailureCategory(), e.getMessage(), e);
        } catch (SmsProvider.SmsDeliveryException e) {
            // SMS is unconfigured; treat as PERMANENT so it isn't retried.
            handleFailure(entry, FailureCategory.PERMANENT, e.getMessage(), e);
        } catch (RuntimeException e) {
            handleFailure(entry, FailureCategory.TRANSIENT, e.getMessage(), e);
        }
    }

    private void handleFailure(NotificationLog entry,
                               FailureCategory category,
                               String error,
                               RuntimeException cause) {
        Instant now = Instant.now(clock);
        boolean willRetryViaKafka = failFast && category == FailureCategory.TRANSIENT;

        if (willRetryViaKafka) {
            // Do NOT persist failure state. Throw; the @Transactional(REQUIRES_NEW)
            // rolls back — including the markProcessing. On Kafka redelivery,
            // the row is either gone (first attempt) or untouched (prior attempt).
            log.warn("Notification {} transient failure (attempt {}, will retry via Kafka): {}",
                    entry.getId(), entry.getAttemptCount(), cause.getMessage());
            throw cause;
        }

        entry.markFailed(category.name(), error, now);
        repository.saveAndFlush(entry);
        log.warn("Notification {} permanently failed (category={}): {}",
                entry.getId(), category, cause.getMessage());
    }

    private void dispatchEmail(NotificationRequestedEvent event, NotificationType type) {
        String templateName = templateNameFor(type);
        Map<String, String> variables = event.templateData();
        TemplateRenderer.Rendered rendered = templateRenderer.render(templateName, variables);

        if (emailProvider instanceof SmtpEmailProvider smtp) {
            smtp.sendHtml(event.recipient(), rendered.subject(), rendered.html(), rendered.text());
        } else {
            emailProvider.send(event.recipient(), rendered.subject(), rendered.text());
        }
    }

    private void dispatchSms(NotificationRequestedEvent event, NotificationType type) {
        TemplateRenderer.Rendered rendered = templateRenderer.render(
                templateNameFor(type), event.templateData());
        smsProvider.send(event.recipient(), rendered.text());
    }

    private static String templateNameFor(NotificationType type) {
        return switch (type) {
            case OTP -> "otp-email";
            case IDENTITY_NUMBER_ISSUED -> "identity-issued";
            case VOTER_ID_ISSUED -> "voter-id-issued";
            case RECOVERY_ALERT -> "recovery-alert";
            case RESULT_ANNOUNCEMENT -> "result-announcement";
            case ADMIN_INVITATION -> "admin-invitation";
        };
    }
}
package com.votingapp.notification.enums;

/**
 * Lifecycle of a notification dispatch attempt.
 *
 * <pre>
 *   PENDING             → just created, not yet attempted
 *   PROCESSING          → currently being sent
 *   ACCEPTED_BY_PROVIDER → SMTP accepted the message (NOT proof of delivery)
 *   RETRY_SCHEDULED     → a transient failure occurred; retry will be attempted
 *   FAILED              → permanent failure or retries exhausted; no further attempt
 *   DELIVERED           → provider webhook confirmed delivery (future — requires Brevo webhook)
 *   BOUNCED             → provider webhook reported a bounce (future)
 * </pre>
 *
 * <p>CRITICAL: ACCEPTED_BY_PROVIDER does not mean the recipient received the
 * email. SMTP acceptance only confirms the sending MTA accepted the message.
 * Use DELIVERED only when a verified provider event confirms it.
 *
 * <p>PENDING and PROCESSING are both "in-flight" states. A notification that
 * gets stuck in PROCESSING for more than N minutes is considered abandoned
 * and re-queued by the retry scheduler.
 */
public enum NotificationStatus {
    PENDING,
    PROCESSING,
    ACCEPTED_BY_PROVIDER,
    RETRY_SCHEDULED,
    FAILED,
    DELIVERED,
    BOUNCED
}
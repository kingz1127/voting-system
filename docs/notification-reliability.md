# Notification reliability

This document describes how the notification pipeline handles failures, and
what is planned for future improvements.

## Current state (Scope B — PR 1)

- Real SMTP delivery via `SmtpEmailProvider` (Brevo-compatible).
- Kafka-level retry: `ExponentialBackOffWithMaxRetries(5)`, 30s initial
  interval, 2.0 multiplier, 30min max interval.
- Dead-letter topic at `<topic>.DLT`. Events that exhaust retries route
  there for manual inspection.
- `NotificationLog` records every attempt with `status`, `attemptCount`,
  `failureCategory`, `errorMessage`, `providerMessageId` (if available).
- `/actuator/health` includes `emailProvider` check.

## Known limitations

### OTPs travel through Kafka

The `NotificationRequestedEvent.templateData` map carries plaintext OTPs.
Kafka retains messages for its configured retention period (default 7
days). This is a known privacy limitation.

### No automatic reissue on delivery failure

If a notification fails transiently after all Kafka retries, the event
goes to the dead-letter topic and the user does not receive the email
(unless the failure resolved before the last retry). For OTPs
specifically, the user must use the client's "resend" button, which
triggers `POST /auth/otp/resend` (auth-service) or
`POST /identity/{id}/resend-verification` (identity-service) to issue a
fresh OTP.

### No delivery webhooks

`NotificationStatus.DELIVERED` and `NotificationStatus.BOUNCED` exist in
the enum but are never populated. Brevo's webhook (which confirms actual
inbox delivery or bounce) would require a public endpoint on
notification-service and a Brevo webhook subscription. Not implemented.

### No outbox pattern

Notifications are published from within the calling service's
transaction. A crash between the DB commit and the Kafka publish could
lose the notification event. A transactional outbox in auth-service and
identity-service would close this.

## Scope C (planned)

The following changes are planned for Scope C:

1. **OTP by reference.** `NotificationRequestedEvent.templateData` carries
   a `verificationRef` UUID instead of the plaintext OTP. Notification-
   service calls back to identity-service (or auth-service) via an
   internal endpoint to fetch the OTP at send time. Kafka never sees the
   plaintext OTP.
2. **Automatic reissue.** Failed notifications trigger a callback to the
   originating service, which issues a fresh OTP and publishes a new
   `notification.requested` event.
3. **Delivery webhooks.** Brevo webhook integration populates `DELIVERED`
   and `BOUNCED` statuses.
4. **Transactional outbox.** auth-service and identity-service write
   notification intents to an outbox table in the same transaction as
   the originating operation. A separate poller publishes them.

Scope C is documented in `docs/architecture-decisions.md` as ADR-014
(planned).
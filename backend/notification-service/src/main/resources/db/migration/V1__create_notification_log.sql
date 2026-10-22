-- notification-service — initial schema.
--
-- Deliberately does NOT store the notification body (OTP, reset link, etc.).
-- The body is held in memory during dispatch and passed to the provider.
-- Only the metadata needed for auditing and troubleshooting is persisted.

CREATE TABLE notification_log (
                                  id              UUID         PRIMARY KEY,
                                  recipient       VARCHAR(320) NOT NULL,
                                  type            VARCHAR(64)  NOT NULL,
                                  channel         VARCHAR(32)  NOT NULL,
                                  status          VARCHAR(32)  NOT NULL,
                                  error_message   VARCHAR(500),
                                  sent_at         TIMESTAMPTZ,
                                  created_at      TIMESTAMPTZ  NOT NULL,
                                  CONSTRAINT ck_notification_channel CHECK (channel IN ('EMAIL', 'SMS')),
                                  CONSTRAINT ck_notification_status CHECK (status IN ('QUEUED', 'SENT', 'FAILED'))
);

CREATE INDEX idx_notification_log_recipient ON notification_log (recipient);
CREATE INDEX idx_notification_log_status ON notification_log (status);
CREATE INDEX idx_notification_log_created_at ON notification_log (created_at);
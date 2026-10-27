-- Extends notification_log for the retry pipeline (Scope B).
--
-- Adds:
--   attempt_count, max_attempts  — retry budget tracking
--   failure_category             — TRANSIENT / PERMANENT
--   provider_message_id          — provider's message identifier, if available
--   next_retry_at                — when to retry (null if not scheduled)
--   last_attempt_at              — when the last attempt was made
--   version                      — optimistic locking
--
-- Migrates existing rows:
--   QUEUED  -> PENDING
--   SENT    -> ACCEPTED_BY_PROVIDER
--   FAILED  -> FAILED (unchanged)
--
-- Replaces the status CHECK constraint with the new lifecycle.
--
-- ORDER MATTERS: the old constraint must be dropped BEFORE any UPDATE
-- that introduces new status values. Otherwise the UPDATE fails with
-- "violates check constraint ck_notification_status".

-- 1. Add new columns with defaults so existing rows are valid.
ALTER TABLE notification_log
    ADD COLUMN attempt_count        INT         NOT NULL DEFAULT 0,
    ADD COLUMN max_attempts         INT         NOT NULL DEFAULT 5,
    ADD COLUMN failure_category     VARCHAR(32),
    ADD COLUMN provider_message_id  VARCHAR(200),
    ADD COLUMN next_retry_at        TIMESTAMPTZ,
    ADD COLUMN last_attempt_at      TIMESTAMPTZ,
    ADD COLUMN version              BIGINT      NOT NULL DEFAULT 0;

-- 2. Drop the old status constraint FIRST.
ALTER TABLE notification_log
DROP CONSTRAINT ck_notification_status;

-- 3. Migrate existing status values.
UPDATE notification_log SET status = 'PENDING'              WHERE status = 'QUEUED';
UPDATE notification_log SET status = 'ACCEPTED_BY_PROVIDER' WHERE status = 'SENT';
-- FAILED rows are already compatible.

-- 4. Add the new status constraint.
ALTER TABLE notification_log
    ADD CONSTRAINT ck_notification_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'ACCEPTED_BY_PROVIDER',
                          'RETRY_SCHEDULED', 'FAILED', 'DELIVERED', 'BOUNCED'));

-- 5. Constraint on failure_category when present.
ALTER TABLE notification_log
    ADD CONSTRAINT ck_notification_failure_category
        CHECK (failure_category IS NULL
            OR failure_category IN ('TRANSIENT', 'PERMANENT'));

-- 6. Backfill attempt_count and last_attempt_at for existing SENT rows.
UPDATE notification_log SET attempt_count = 1
WHERE status = 'ACCEPTED_BY_PROVIDER' AND attempt_count = 0;
UPDATE notification_log SET last_attempt_at = sent_at
WHERE status = 'ACCEPTED_BY_PROVIDER' AND last_attempt_at IS NULL;

-- 7. Partial index for future retry scheduler (Scope C).
CREATE INDEX idx_notification_log_next_retry
    ON notification_log (status, next_retry_at)
    WHERE status = 'RETRY_SCHEDULED';
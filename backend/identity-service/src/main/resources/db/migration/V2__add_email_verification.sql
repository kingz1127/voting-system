-- Identity-service — adds email verification and duplicate prevention.
--
-- Changes to identity_registration:
--   * Adds email_verified_at (nullable) and email_verification_attempts (non-null, default 0)
--   * Adds two unique constraints for duplicate prevention:
--       - uk_identity_email       (email must be unique across registrations)
--       - uk_identity_name_dob    (normalized name + date of birth must be unique)
--   * Expands the status CHECK constraint to include the new values
--     PENDING_EMAIL_VERIFICATION and EMAIL_VERIFIED.
--
-- New table email_verification_token:
--   * Stores hashed OTPs only. Plaintext never persists.
--   * One row per issue; a new OTP invalidates the previous row (see below).
--
-- Data migration:
--   * Existing rows get PENDING_EMAIL_VERIFICATION status (they have not
--     verified email yet, and there is no historical verification data).
--   * Existing rows with the same email or (name, DOB) will cause the new
--     unique constraints to fail. This is intentional — a duplicate in the
--     data is a bug that must be cleaned up before the constraint can be
--     added. The migration fails loudly rather than silently dropping rows.
--     If your dev database has duplicates, delete them manually before
--     running this migration. See docs/identity-email-verification.md.

-- 1. Add new columns to identity_registration.
ALTER TABLE identity_registration
    ADD COLUMN email_verified_at           TIMESTAMPTZ,
    ADD COLUMN email_verification_attempts INT NOT NULL DEFAULT 0;

-- 2. Migrate existing rows. Before this migration, status was ACTIVE by
--    default, which cannot be trusted as "email verified" because no
--    verification ever happened. Set to PENDING_EMAIL_VERIFICATION.
--    (Rows in FLAGGED_DUPLICATE or REVOKED keep their status.)
UPDATE identity_registration
SET status = 'PENDING_EMAIL_VERIFICATION'
WHERE status = 'ACTIVE';

-- 3. Expand the status CHECK constraint.
ALTER TABLE identity_registration
DROP CONSTRAINT ck_identity_status;
ALTER TABLE identity_registration
    ADD CONSTRAINT ck_identity_status CHECK (status IN (
                                                        'PENDING_EMAIL_VERIFICATION',
                                                        'EMAIL_VERIFIED',
                                                        'ACTIVE',
                                                        'FLAGGED_DUPLICATE',
                                                        'REVOKED'
        ));

-- 4. Duplicate prevention constraints. These will FAIL if the existing data
--    contains duplicates. That is intentional.
ALTER TABLE identity_registration
    ADD CONSTRAINT uk_identity_email UNIQUE (email);

-- Normalized name + DOB. Uses LOWER(TRIM()) for the name so that
-- "Ada Nwosu", "ada nwosu", and "ADA NWOSU" collide.
-- (Full diacritic stripping is done in the application; the constraint
-- catches the common case. The application-level check is stricter.)
CREATE UNIQUE INDEX uk_identity_name_dob
    ON identity_registration (LOWER(TRIM(full_name)), date_of_birth);

-- 5. New table for verification OTPs.
CREATE TABLE email_verification_token (
                                          id              UUID         PRIMARY KEY,
                                          identity_id     UUID         NOT NULL REFERENCES identity_registration(id) ON DELETE CASCADE,
                                          token_hash      VARCHAR(128) NOT NULL,
                                          expires_at      TIMESTAMPTZ  NOT NULL,
                                          consumed_at     TIMESTAMPTZ,
                                          attempts        INT          NOT NULL DEFAULT 0,
                                          created_at      TIMESTAMPTZ  NOT NULL,
                                          CONSTRAINT ck_email_verification_attempts_nonneg CHECK (attempts >= 0)
);

-- Index for the "find the current unconsumed token for this identity" query.
CREATE INDEX idx_email_verification_identity_active
    ON email_verification_token (identity_id)
    WHERE consumed_at IS NULL;

-- Prevent two unconsumed tokens for the same identity. Issuing a new OTP
-- first consumes the old one in the same transaction, so the partial unique
-- index is satisfied.
CREATE UNIQUE INDEX uk_email_verification_identity_unconsumed
    ON email_verification_token (identity_id)
    WHERE consumed_at IS NULL;
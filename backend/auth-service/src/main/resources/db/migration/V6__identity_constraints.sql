-- Brings the identity tables (merged into auth-service) in line with the old
-- standalone identity-service schema. V5 created the tables without these.
-- If this fails on duplicates, delete the duplicate rows first, then rerun.

ALTER TABLE identity_registration
    ADD CONSTRAINT ck_identity_status CHECK (status IN (
                                                        'PENDING_EMAIL_VERIFICATION', 'EMAIL_VERIFIED', 'ACTIVE', 'FLAGGED_DUPLICATE', 'REVOKED'));

ALTER TABLE identity_registration
    ADD CONSTRAINT uk_identity_email UNIQUE (email);

CREATE UNIQUE INDEX IF NOT EXISTS uk_identity_name_dob
    ON identity_registration (LOWER(TRIM(full_name)), date_of_birth);

CREATE INDEX IF NOT EXISTS idx_identity_status ON identity_registration (status);

-- At most one unconsumed OTP per identity.
CREATE UNIQUE INDEX IF NOT EXISTS uk_email_verification_identity_unconsumed
    ON email_verification_token (identity_id)
    WHERE consumed_at IS NULL;

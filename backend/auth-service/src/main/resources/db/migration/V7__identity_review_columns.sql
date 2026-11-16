-- Support-desk review trail for identity registrations.
ALTER TABLE identity_registration
    ADD COLUMN IF NOT EXISTS review_note VARCHAR(500),
    ADD COLUMN IF NOT EXISTS reviewed_by UUID,
    ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMPTZ;

ALTER TABLE voter_profile
    ADD COLUMN IF NOT EXISTS date_of_birth VARCHAR(32);
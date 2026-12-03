ALTER TABLE voter.voter_profile
    ADD COLUMN IF NOT EXISTS selfie_path VARCHAR(300);
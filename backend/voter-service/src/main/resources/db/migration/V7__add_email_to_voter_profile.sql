-- V5's file name promised an email column but never created it, while the
-- VoterProfile entity maps one (schema validation fails without it).
ALTER TABLE voter_profile
    ADD COLUMN IF NOT EXISTS email VARCHAR(320);

CREATE INDEX IF NOT EXISTS idx_voter_profile_email ON voter_profile(email);

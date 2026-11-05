-- V5__add_voter_id_to_voter_profile.sql
-- Adds official unique Voter ID column (VTR-YYYY-XXXXXX) issued exclusively upon admin approval

ALTER TABLE voter_profile
    ADD COLUMN voter_id VARCHAR(32) UNIQUE;

CREATE INDEX idx_voter_profile_voter_id ON voter_profile(voter_id);
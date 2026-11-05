-- V6__add_fraud_detection_fields.sql
-- Adds duplicate account detection and fraud risk scoring for Support quality control

ALTER TABLE voter_profile
    ADD COLUMN is_duplicate_suspect BOOLEAN NOT NULL DEFAULT FALSE,
ADD COLUMN duplicate_risk_score DOUBLE PRECISION DEFAULT 0.0,
ADD COLUMN suspected_original_id UUID,
ADD COLUMN suspected_original_voter_id VARCHAR(64),
ADD COLUMN duplicate_reason VARCHAR(500);

CREATE INDEX idx_voter_profile_duplicate ON voter_profile(is_duplicate_suspect);
CREATE INDEX idx_voter_profile_name_state ON voter_profile(registered_state, full_name);
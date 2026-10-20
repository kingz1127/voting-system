-- Adds senatorial district and federal constituency to voter profiles.
--
-- Both fields are derived from (state, LGA) at registration time via the
-- lga_mapping lookup table (added in V3). If the mapping is not found,
-- the fields remain NULL. The voter can still register and vote in
-- President/Governor/Chairman/Councillor races; Senate and House of Reps
-- races are omitted from their ballot.
--
-- This is a documented limitation. See docs/batch6-summary.md and the
-- README for the current LGA coverage.

ALTER TABLE voter_profile
    ADD COLUMN senatorial_district     VARCHAR(100),
    ADD COLUMN federal_constituency    VARCHAR(100);

CREATE INDEX idx_voter_profile_senatorial_district
    ON voter_profile (registered_state, senatorial_district);

CREATE INDEX idx_voter_profile_federal_constituency
    ON voter_profile (registered_state, federal_constituency);
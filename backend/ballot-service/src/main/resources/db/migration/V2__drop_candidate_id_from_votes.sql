-- Removes the plaintext candidate_id column from `votes`.
--
-- WHY: the original V1 migration had both `candidate_id` (plaintext) and
-- `encrypted_choice` (AES-256-GCM ciphertext of the candidate id). Storing
-- both made the encryption meaningless: any DB administrator could read
-- `candidate_id` directly without decrypting anything.
--
-- AFTER this migration:
--   - `votes` contains only `encrypted_choice`, `ballot_token`, and the
--     election/office/timestamp metadata. Nobody with database access alone
--     can determine which candidate a ballot was cast for.
--   - The tally service (Batch 7) must decrypt `encrypted_choice` to know
--     the candidate. That requires the AES key, which is a separate trust
--     decision to be made in Batch 7.
--
-- A test (VoterUnlinkabilityTest) verifies this column cannot be re-added
-- in a future migration without breaking the build.

ALTER TABLE votes DROP COLUMN candidate_id;

DROP INDEX IF EXISTS idx_votes_candidate;
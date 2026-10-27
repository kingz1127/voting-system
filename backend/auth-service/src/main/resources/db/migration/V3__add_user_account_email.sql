-- Auth-service — add email column to user_account.
--
-- Rationale: recovery flow currently uses loginId as the email lookup key.
-- That is incorrect because loginId is the login identifier (Voter ID for
-- voters, "superadmin" for the bootstrap admin), not the email address.
-- PR 3b separates the two concepts.
--
-- Nullable so existing rows (from the old DevDataSeeder) do not block the
-- migration. Partial unique index so non-null emails are unique without
-- forcing a NOT NULL retrofit.
--
-- Backfill strategy: none at migration time. The new SuperAdminBootstrapSeeder
-- populates email for the bootstrap account on next startup. Any legacy
-- superadmin row without an email remains usable for login (by loginId) but
-- not for recovery (by email) until an email is set.

ALTER TABLE user_account
    ADD COLUMN email VARCHAR(320);

CREATE UNIQUE INDEX uk_user_account_email
    ON user_account (email)
    WHERE email IS NOT NULL;

COMMENT ON COLUMN user_account.email IS
    'Contact email. Used for account recovery and notifications. Distinct from login_id which is the authentication identifier (Voter ID for voters, "superadmin" for the bootstrap admin).';
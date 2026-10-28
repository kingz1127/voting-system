-- Adds first_login_completed to user_account.
--
-- Purpose: distinguishes accounts created by admin invitation (which have
-- never completed a first login) from accounts that have logged in and set
-- their own password. Drives the "must change password before using the app"
-- gate enforced by the API gateway.
--
-- Default is TRUE so existing accounts (superadmin, any pre-existing admins)
-- are treated as having completed first login. New invitations set FALSE.

ALTER TABLE user_account
    ADD COLUMN first_login_completed BOOLEAN NOT NULL DEFAULT TRUE;

-- Backfill: existing accounts are assumed to have completed first login
-- (they were created before this feature existed).
UPDATE user_account SET first_login_completed = TRUE WHERE first_login_completed IS NULL;

COMMENT ON COLUMN user_account.first_login_completed IS
    'FALSE for accounts created via admin invitation that have not yet changed their temporary password. Gate enforced by the API gateway (blocks all routes except /auth/change-password and /auth/logout while FALSE).';
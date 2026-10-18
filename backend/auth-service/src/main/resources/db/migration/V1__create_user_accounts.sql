-- auth-service — initial schema.
-- Owns the durable record of user accounts.
-- Sessions, OTPs, recovery state, and refresh-token hashes live in Redis.

CREATE TABLE user_account (
                              id                     UUID         PRIMARY KEY,
                              login_id               VARCHAR(64)  NOT NULL,
                              password_hash          VARCHAR(255) NOT NULL,
                              role                   VARCHAR(32)  NOT NULL,
                              status                 VARCHAR(32)  NOT NULL,
                              app_identity_number    VARCHAR(32),
                              biometric_enrolled     BOOLEAN      NOT NULL DEFAULT FALSE,
                              failed_login_attempts  INT          NOT NULL DEFAULT 0,
                              locked_until           TIMESTAMPTZ,
                              created_at             TIMESTAMPTZ  NOT NULL,
                              updated_at             TIMESTAMPTZ  NOT NULL,
                              version                BIGINT       NOT NULL DEFAULT 0,
                              CONSTRAINT uk_user_account_login_id UNIQUE (login_id),
                              CONSTRAINT ck_user_account_role
                                  CHECK (role IN ('SUPER_ADMIN', 'ADMIN', 'VOTER')),
                              CONSTRAINT ck_user_account_status
                                  CHECK (status IN ('PENDING_VERIFICATION', 'ACTIVE', 'SUSPENDED', 'LOCKED'))
);

CREATE INDEX idx_user_account_status ON user_account (status);
CREATE INDEX idx_user_account_role   ON user_account (role);
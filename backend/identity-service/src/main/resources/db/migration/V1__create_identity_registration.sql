-- Identity Service — initial schema.
-- Every service owns its own schema. This table lives in the `identity` database.

CREATE TABLE identity_registration (
                                       id                   UUID         PRIMARY KEY,
                                       full_name            VARCHAR(200) NOT NULL,
                                       date_of_birth        DATE         NOT NULL,
                                       state_of_origin      VARCHAR(32)  NOT NULL,
                                       lga_of_origin        VARCHAR(100) NOT NULL,
                                       state_of_residence   VARCHAR(32)  NOT NULL,
                                       email                VARCHAR(320) NOT NULL,
                                       selfie_ref           VARCHAR(500) NOT NULL,
                                       app_identity_number  VARCHAR(32),
                                       status               VARCHAR(32)  NOT NULL,
                                       created_at           TIMESTAMPTZ  NOT NULL,
                                       updated_at           TIMESTAMPTZ  NOT NULL,
                                       version              BIGINT       NOT NULL DEFAULT 0,
                                       CONSTRAINT uk_identity_app_identity_number UNIQUE (app_identity_number),
                                       CONSTRAINT ck_identity_status CHECK (status IN ('ACTIVE', 'FLAGGED_DUPLICATE', 'REVOKED'))
);

CREATE INDEX idx_identity_email  ON identity_registration (email);
CREATE INDEX idx_identity_status ON identity_registration (status);
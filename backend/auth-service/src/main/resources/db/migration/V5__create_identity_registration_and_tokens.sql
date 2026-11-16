CREATE TABLE IF NOT EXISTS identity_registration (
                                                     id UUID PRIMARY KEY,
                                                     full_name VARCHAR(200) NOT NULL,
    date_of_birth DATE NOT NULL,
    state_of_origin VARCHAR(32) NOT NULL,
    lga_of_origin VARCHAR(100) NOT NULL,
    state_of_residence VARCHAR(32) NOT NULL,
    email VARCHAR(320) NOT NULL,
    selfie_ref VARCHAR(500) NOT NULL,
    app_identity_number VARCHAR(32) UNIQUE,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    email_verified_at TIMESTAMP WITH TIME ZONE,
                                    email_verification_attempts INT NOT NULL DEFAULT 0
                                    );

CREATE TABLE IF NOT EXISTS email_verification_token (
                                                        id UUID PRIMARY KEY,
                                                        identity_id UUID NOT NULL REFERENCES identity_registration(id),
    token_hash VARCHAR(128) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP WITH TIME ZONE,
    attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
                             );

CREATE INDEX IF NOT EXISTS idx_email_verification_identity_active
    ON email_verification_token(identity_id);
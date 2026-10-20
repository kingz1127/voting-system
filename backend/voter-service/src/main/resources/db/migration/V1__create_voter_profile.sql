-- voter-service — initial schema.
-- Owns voter profiles with jurisdiction locked in at verification time.
--
-- VoterBallotStatus (one row per voter per office: hasVoted flag) is
-- DELIBERATELY absent. Per decision D6=C, it will be added in Batch 6
-- alongside ballot-service, when there is a real writer for it. Adding
-- an empty, unwritten table now would violate the "no placeholders" rule.

CREATE TABLE voter_profile (
                               id                       UUID         PRIMARY KEY,
                               user_id                  UUID         NOT NULL,
                               app_identity_number      VARCHAR(32)  NOT NULL,
                               full_name                VARCHAR(200) NOT NULL,
                               registered_state         VARCHAR(32)  NOT NULL,
                               registered_lga           VARCHAR(100) NOT NULL,
                               registered_ward          VARCHAR(100) NOT NULL,
                               verification_status      VARCHAR(32)  NOT NULL,
                               verified_by_admin_id     UUID,
                               verified_at              TIMESTAMPTZ,
                               rejection_reason         VARCHAR(500),
                               created_at               TIMESTAMPTZ  NOT NULL,
                               updated_at               TIMESTAMPTZ  NOT NULL,
                               version                  BIGINT       NOT NULL DEFAULT 0,
                               CONSTRAINT uk_voter_profile_user_id UNIQUE (user_id),
                               CONSTRAINT uk_voter_profile_ain UNIQUE (app_identity_number),
                               CONSTRAINT ck_voter_profile_status
                                   CHECK (verification_status IN ('PENDING_VERIFICATION', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_voter_profile_status   ON voter_profile (verification_status);
CREATE INDEX idx_voter_profile_state    ON voter_profile (registered_state);
CREATE INDEX idx_voter_profile_state_lga ON voter_profile (registered_state, registered_lga);
-- candidate-service — initial schema.

CREATE TABLE candidate (
                           id                         UUID         PRIMARY KEY,
                           name                       VARCHAR(200) NOT NULL,
                           party_id                   UUID         NOT NULL,
                           office_id                  UUID         NOT NULL,
                           election_cycle_id          UUID         NOT NULL,
                           jurisdiction_value         VARCHAR(200) NOT NULL,
                           photo_ref                  VARCHAR(500),
                           manifesto                  TEXT,
                           status                     VARCHAR(32)  NOT NULL,
                           registered_by_admin_id     UUID         NOT NULL,
                           approved_by_admin_id       UUID,
                           approved_at                TIMESTAMPTZ,
                           rejection_reason           VARCHAR(500),
                           created_at                 TIMESTAMPTZ  NOT NULL,
                           updated_at                 TIMESTAMPTZ  NOT NULL,
                           version                    BIGINT       NOT NULL DEFAULT 0,
                           CONSTRAINT ck_candidate_status
                               CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_candidate_office    ON candidate (office_id);
CREATE INDEX idx_candidate_cycle     ON candidate (election_cycle_id);
CREATE INDEX idx_candidate_party     ON candidate (party_id);
CREATE INDEX idx_candidate_status    ON candidate (status);

-- A candidate is uniquely identified by (name, party, office, election_cycle).
-- This prevents registering the same person twice for the same office under
-- the same party. It does not prevent different candidates with the same name
-- in different parties.
CREATE UNIQUE INDEX uk_candidate_identity
    ON candidate (election_cycle_id, office_id, party_id, lower(name));
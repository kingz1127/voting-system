-- ballot-service — initial schema.
--
-- THREE tables, each serving a distinct purpose. Read this file carefully:
-- every detail here is a security decision from Batch 6, Section D11.
--
-- 1. votes               — the encrypted vote record. No linkage to any voter.
-- 2. voter_ballot_status — the "has this voter voted for this office" record.
--                          No linkage to any specific vote.
-- 3. vote_outbox         — reliable publication to Kafka.
--
-- ------------------------------------------------------------------
-- CRITICAL: There is NO foreign key between votes and voter_ballot_status.
-- CRITICAL: There is NO field in `votes` that identifies the voter.
-- CRITICAL: There is NO field in `voter_ballot_status` that identifies the vote.
--
-- A test (VoterUnlinkabilityTest in Batch 6.4) verifies this by querying
-- information_schema. If a future migration adds a linking column or FK,
-- that test fails and blocks the build.
-- ------------------------------------------------------------------

CREATE TABLE votes (
                       id                UUID         PRIMARY KEY,
                       election_cycle_id UUID         NOT NULL,
                       office_id         UUID         NOT NULL,
                       candidate_id      UUID         NOT NULL,
                       ballot_token      UUID         NOT NULL,
                       encrypted_choice  TEXT         NOT NULL,
                       cast_at           TIMESTAMPTZ  NOT NULL,
                       CONSTRAINT uk_votes_ballot_token UNIQUE (ballot_token)
);

CREATE INDEX idx_votes_election_office ON votes (election_cycle_id, office_id);
CREATE INDEX idx_votes_candidate ON votes (candidate_id);

-- voter_ballot_status: one row per (voter, election_cycle, office).
-- Enforces the one-vote-per-office rule via the unique constraint.
CREATE TABLE voter_ballot_status (
                                     id                UUID         PRIMARY KEY,
                                     voter_id          UUID         NOT NULL,
                                     election_cycle_id UUID         NOT NULL,
                                     office_id         UUID         NOT NULL,
                                     has_voted         BOOLEAN      NOT NULL DEFAULT FALSE,
                                     voted_at          TIMESTAMPTZ,
                                     created_at        TIMESTAMPTZ  NOT NULL,
                                     CONSTRAINT uk_voter_ballot_status_unique UNIQUE (voter_id, election_cycle_id, office_id)
);

CREATE INDEX idx_voter_ballot_status_election_office
    ON voter_ballot_status (election_cycle_id, office_id);

-- vote_outbox: reliable publication to Kafka (transactional outbox pattern).
-- The vote row and the outbox row are written in the SAME transaction.
-- A scheduled publisher reads unsent outbox rows, publishes to Kafka,
-- and marks them sent. If the process crashes between DB commit and publish,
-- the outbox row persists and is retried on restart.
CREATE TABLE vote_outbox (
                             id             UUID         PRIMARY KEY,
                             event_type     VARCHAR(64)  NOT NULL,
                             event_payload  TEXT         NOT NULL,
                             created_at     TIMESTAMPTZ  NOT NULL,
                             sent_at        TIMESTAMPTZ,
                             attempts       INT          NOT NULL DEFAULT 0,
                             last_error     TEXT
);

CREATE INDEX idx_vote_outbox_unsent ON vote_outbox (created_at)
    WHERE sent_at IS NULL;
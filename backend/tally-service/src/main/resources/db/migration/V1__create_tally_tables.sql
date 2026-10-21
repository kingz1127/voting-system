-- tally-service — initial schema.
--
-- Two tables:
--   1. tally_entry        — the aggregate count per (election_cycle, office, candidate).
--                           Plus the previous_hash and current_hash that form a hash chain.
--   2. processed_ballots  — idempotency: prevents duplicate vote.cast events from
--                           double-counting. ballot_token is the primary key.
--
-- Hash chain: each tally_entry has a hash computed from:
--   (election_cycle_id, office_id, candidate_id, aggregate_count, previous_hash)
-- concatenated in canonical order and SHA-256-hashed. Any modification to any
-- earlier row breaks the chain. The chain is per (election_cycle, office) — a
-- single linear history per race.

CREATE TABLE tally_entry (
                             id                UUID         PRIMARY KEY,
                             election_cycle_id UUID         NOT NULL,
                             office_id         UUID         NOT NULL,
                             candidate_id      UUID         NOT NULL,
                             aggregate_count   BIGINT       NOT NULL,
                             previous_hash     VARCHAR(64)  NOT NULL,   -- 64 hex chars = SHA-256
                             current_hash      VARCHAR(64)  NOT NULL,
                             updated_at        TIMESTAMPTZ  NOT NULL,
                             sequence_number   BIGINT       NOT NULL,
                             CONSTRAINT uk_tally_chain_position
                                 UNIQUE (election_cycle_id, office_id, sequence_number)
);

CREATE INDEX idx_tally_entry_election_office
    ON tally_entry (election_cycle_id, office_id);

CREATE INDEX idx_tally_entry_candidate
    ON tally_entry (candidate_id);

CREATE TABLE processed_ballots (
                                   ballot_token      UUID         PRIMARY KEY,
                                   processed_at      TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_processed_ballots_processed_at
    ON processed_ballots (processed_at);
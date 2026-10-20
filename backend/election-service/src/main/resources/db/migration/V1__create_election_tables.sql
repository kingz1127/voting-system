-- election-service — initial schema.
-- Owns election cycles, offices, and parties.

CREATE TABLE party (
                       id           UUID         PRIMARY KEY,
                       name         VARCHAR(200) NOT NULL,
                       abbreviation VARCHAR(20)  NOT NULL,
                       logo_ref     VARCHAR(500),
                       created_at   TIMESTAMPTZ  NOT NULL,
                       updated_at   TIMESTAMPTZ  NOT NULL,
                       version      BIGINT       NOT NULL DEFAULT 0,
                       CONSTRAINT uk_party_name UNIQUE (name),
                       CONSTRAINT uk_party_abbreviation UNIQUE (abbreviation)
);

CREATE TABLE election_cycle (
                                id              UUID         PRIMARY KEY,
                                year            INT          NOT NULL,
                                start_date_time TIMESTAMPTZ  NOT NULL,
                                end_date_time   TIMESTAMPTZ  NOT NULL,
                                status          VARCHAR(32)  NOT NULL,
                                created_at      TIMESTAMPTZ  NOT NULL,
                                updated_at      TIMESTAMPTZ  NOT NULL,
                                version         BIGINT       NOT NULL DEFAULT 0,
                                CONSTRAINT ck_election_cycle_status
                                    CHECK (status IN ('SCHEDULED', 'ACTIVE', 'CLOSED')),
                                CONSTRAINT ck_election_cycle_dates
                                    CHECK (end_date_time > start_date_time)
);

CREATE INDEX idx_election_cycle_status ON election_cycle (status);
CREATE INDEX idx_election_cycle_end_time ON election_cycle (end_date_time);

CREATE TABLE office (
                        id                 UUID         PRIMARY KEY,
                        election_cycle_id  UUID         NOT NULL,
                        type               VARCHAR(32)  NOT NULL,
                        jurisdiction_level VARCHAR(32)  NOT NULL,
                        jurisdiction_value VARCHAR(200) NOT NULL,
                        created_at         TIMESTAMPTZ  NOT NULL,
                        updated_at         TIMESTAMPTZ  NOT NULL,
                        version            BIGINT       NOT NULL DEFAULT 0,
                        CONSTRAINT fk_office_election_cycle
                            FOREIGN KEY (election_cycle_id) REFERENCES election_cycle (id),
                        CONSTRAINT ck_office_type
                            CHECK (type IN ('PRESIDENT', 'GOVERNOR', 'SENATOR', 'HOUSE_OF_REPS', 'CHAIRMAN', 'COUNCILLOR')),
                        CONSTRAINT ck_office_jurisdiction_level
                            CHECK (jurisdiction_level IN ('NATIONAL', 'STATE', 'SENATORIAL_DISTRICT',
                                                          'FEDERAL_CONSTITUENCY', 'LGA', 'WARD'))
);

CREATE INDEX idx_office_election_cycle ON office (election_cycle_id);
CREATE INDEX idx_office_jurisdiction ON office (jurisdiction_level, jurisdiction_value);

-- One office type per election cycle per jurisdiction.
-- e.g. no two PRESIDENT offices in the same cycle (jurisdiction_value would
-- be "NG"), no two GOVERNOR offices for Lagos in the same cycle, etc.
CREATE UNIQUE INDEX uk_office_cycle_type_jurisdiction
    ON office (election_cycle_id, type, jurisdiction_value);
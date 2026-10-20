-- Lookup table mapping (state, LGA) to senatorial district and federal
-- constituency.
--
-- In a full production build, this table is populated from INEC's
-- delimitation dataset. In this demo project, only a representative
-- subset (Lagos and Kano) is seeded. LGAs not in this table have no
-- mapping, and Senate/House of Reps races are omitted from those voters'
-- ballots. This is documented.

CREATE TABLE lga_mapping (
                             id                     UUID         PRIMARY KEY,
                             state                  VARCHAR(32)  NOT NULL,
                             lga                    VARCHAR(100) NOT NULL,
                             senatorial_district    VARCHAR(100) NOT NULL,
                             federal_constituency   VARCHAR(100) NOT NULL,
                             created_at             TIMESTAMPTZ  NOT NULL,
                             CONSTRAINT uk_lga_mapping_state_lga UNIQUE (state, lga)
);

CREATE INDEX idx_lga_mapping_state ON lga_mapping (state);
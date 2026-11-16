-- Transactional outbox for events published by election-service.
-- Written in the SAME transaction as the state change (e.g. force-close), then
-- published to Kafka by ElectionOutboxPublisher. Guarantees the wipe event is
-- never lost if Kafka is down at the moment of the force-close.
CREATE TABLE election_outbox (
    id             UUID          PRIMARY KEY,
    topic          VARCHAR(100)  NOT NULL,
    event_key      VARCHAR(100)  NOT NULL,
    type_id        VARCHAR(200)  NOT NULL,
    event_payload  TEXT          NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL,
    sent_at        TIMESTAMPTZ,
    attempts       INT           NOT NULL DEFAULT 0,
    last_error     TEXT
);

CREATE INDEX idx_election_outbox_unsent ON election_outbox (created_at) WHERE sent_at IS NULL;

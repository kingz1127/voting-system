-- Adds durable tracking of who closed an election and why.
--
-- An audit event for the closure is added when the audit-service arrives
-- in a later batch. Until then, this table's fields are the authoritative
-- record of closure reason, closer, and time.
--
-- All four fields are NULL for elections that close automatically via
-- scheduled end time (the "closer" is the system, not a user).

ALTER TABLE election_cycle
    ADD COLUMN closed_at     TIMESTAMPTZ,
    ADD COLUMN closed_by     UUID,
    ADD COLUMN close_reason  VARCHAR(500),
    ADD COLUMN closure_kind  VARCHAR(32);

-- closure_kind: 'SCHEDULED' (automatic at end time) or 'FORCED' (Super Admin).
-- Constrained so we cannot accidentally store other values.
ALTER TABLE election_cycle
    ADD CONSTRAINT ck_election_cycle_closure_kind
        CHECK (closure_kind IS NULL OR closure_kind IN ('SCHEDULED', 'FORCED'));
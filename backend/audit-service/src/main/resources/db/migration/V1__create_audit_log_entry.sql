-- audit-service — initial schema.
--
-- APPEND-ONLY: no UPDATE, no DELETE from the application. The application
-- user in production should have INSERT and SELECT only. This migration
-- creates the table; the privileges are set at deploy time (Batch 10).

CREATE TABLE audit_log_entry (
                                 event_id     UUID         PRIMARY KEY,
                                 actor_id     UUID,
                                 actor_role   VARCHAR(32),
                                 action_type  VARCHAR(64)  NOT NULL,
                                 target_id    UUID,
                                 reason       VARCHAR(500),
                                 metadata     TEXT,
                                 occurred_at  TIMESTAMPTZ  NOT NULL,
                                 CONSTRAINT ck_audit_action_type CHECK (action_type IN (
                                                                                        'ADMIN_ASSIGNED', 'CANDIDATE_APPROVED', 'ELECTION_FORCE_CLOSED',
                                                                                        'VOTER_VERIFIED', 'VOTER_REJECTED', 'RECOVERY_REQUESTED',
                                                                                        'LOGIN_DEVICE_CHANGED', 'IDENTITY_DUPLICATE_FLAGGED'))
);

CREATE INDEX idx_audit_actor ON audit_log_entry (actor_id);
CREATE INDEX idx_audit_action ON audit_log_entry (action_type);
CREATE INDEX idx_audit_target ON audit_log_entry (target_id);
CREATE INDEX idx_audit_occurred ON audit_log_entry (occurred_at);
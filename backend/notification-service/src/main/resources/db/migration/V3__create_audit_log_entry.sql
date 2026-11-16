CREATE TABLE IF NOT EXISTS audit_log_entry (
                                               event_id UUID PRIMARY KEY,
                                               actor_id UUID,
                                               actor_role VARCHAR(32),
    action_type VARCHAR(64) NOT NULL,
    target_id UUID,
    reason VARCHAR(500),
    metadata TEXT,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL
                              );

CREATE INDEX IF NOT EXISTS idx_audit_actor ON audit_log_entry(actor_id);
CREATE INDEX IF NOT EXISTS idx_audit_action ON audit_log_entry(action_type);
CREATE INDEX IF NOT EXISTS idx_audit_target ON audit_log_entry(target_id);
CREATE INDEX IF NOT EXISTS idx_audit_occurred ON audit_log_entry(occurred_at);
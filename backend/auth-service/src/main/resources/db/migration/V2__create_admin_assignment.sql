-- auth-service — admin assignments.
-- A single row is one authorization grant. Soft-deleted via revoked_at.
-- scope_value is opaque to auth-service (see ADR-009, Batch 11).

CREATE TABLE admin_assignment (
                                  id                    UUID         PRIMARY KEY,
                                  admin_id              UUID         NOT NULL,
                                  scope_type            VARCHAR(32)  NOT NULL,
                                  scope_value           VARCHAR(200) NOT NULL,
                                  assigned_by_admin_id  UUID         NOT NULL,
                                  assigned_at           TIMESTAMPTZ  NOT NULL,
                                  revoked_at            TIMESTAMPTZ,
                                  notes                 VARCHAR(500),
                                  version               BIGINT       NOT NULL DEFAULT 0,
                                  CONSTRAINT fk_admin_assignment_admin
                                      FOREIGN KEY (admin_id) REFERENCES user_account (id),
                                  CONSTRAINT fk_admin_assignment_assigned_by
                                      FOREIGN KEY (assigned_by_admin_id) REFERENCES user_account (id),
                                  CONSTRAINT ck_admin_assignment_scope_type
                                      CHECK (scope_type IN ('OFFICE', 'JURISDICTION')),
                                  CONSTRAINT ck_admin_assignment_scope_value_not_blank
                                      CHECK (length(trim(scope_value)) > 0)
);

CREATE INDEX idx_admin_assignment_admin_id ON admin_assignment (admin_id);
CREATE INDEX idx_admin_assignment_active   ON admin_assignment (admin_id, revoked_at);

-- Prevent duplicate active grants of the same scope to the same admin.
-- Partial unique index on "active rows only".
CREATE UNIQUE INDEX uk_admin_assignment_active_unique
    ON admin_assignment (admin_id, scope_type, scope_value)
    WHERE revoked_at IS NULL;
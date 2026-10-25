# Database Design

**Last updated:** Batch 11.1

Nine PostgreSQL 16 databases, one per stateful service. Flyway owns the schema; Hibernate runs with `ddl-auto: validate`. No database is shared between services.

## Connection

| Database | Host:Port | User | Initial migration |
|---|---|---|---|
| identity | postgres:5432 / localhost:5432 | postgres / adedeji1127 (dev only) | `identity-service/src/main/resources/db/migration/V1__init.sql` |
| auth | ... | ... | `auth-service/.../V1__init.sql` + `V2__...` |
| election | ... | ... | `election-service/.../V1__init.sql` |
| candidate | ... | ... | `candidate-service/.../V1__init.sql` |
| voter | ... | ... | `voter-service/.../V1__init.sql` |
| ballot | ... | ... | `ballot-service/.../V1__init.sql` + `V2__encrypt_vote_choice.sql` |
| tally | ... | ... | `tally-service/.../V1__init.sql` |
| notification | ... | ... | `notification-service/.../V1__init.sql` |
| audit | ... | ... | `audit-service/.../V1__init.sql` |

**Dev credentials are placeholders.** Never commit real credentials. Production uses Kubernetes Secrets or a secret manager.

## Schemas by service

### `identity` (identity-service)

```sql
CREATE TABLE identity_registration (
    id UUID PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    year_of_birth INT NOT NULL,
    lga_of_origin VARCHAR(255),
    state_of_origin VARCHAR(64) NOT NULL,
    state_of_residence VARCHAR(64) NOT NULL,
    email VARCHAR(255) NOT NULL,
    selfie_ref VARCHAR(512),
    app_identity_number VARCHAR(32) UNIQUE NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_identity_ain ON identity_registration(app_identity_number);
CREATE INDEX idx_identity_status ON identity_registration(status);

```
### `auth` (auth-service)

```sql
CREATE TABLE user_account (
    id UUID PRIMARY KEY,
    voter_id VARCHAR(32) UNIQUE,  -- the login identifier
    username VARCHAR(64) UNIQUE,  -- for admin accounts
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(16) NOT NULL,     -- SUPER_ADMIN | ADMIN | VOTER
    status VARCHAR(32) NOT NULL,   -- PENDING_VERIFICATION | ACTIVE | SUSPENDED | LOCKED
    app_identity_number VARCHAR(32),
    biometric_enrolled BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE device_session (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES user_account(id),
    device_id VARCHAR(128) NOT NULL,
    session_token_hash VARCHAR(255) NOT NULL,
    last_seen_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX idx_device_session_user_device
  ON device_session(user_id, device_id);

CREATE TABLE admin_assignment (
    id UUID PRIMARY KEY,
    admin_id UUID NOT NULL REFERENCES user_account(id),
    scope_type VARCHAR(32) NOT NULL,  -- OFFICE | JURISDICTION
    scope_value VARCHAR(128) NOT NULL,
    assigned_by UUID NOT NULL,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT now()
);


```
### `election` (election-service)

```sql
CREATE TABLE election_cycle (
    id UUID PRIMARY KEY,
    year INT NOT NULL,
    start_date_time TIMESTAMPTZ NOT NULL,
    end_date_time TIMESTAMPTZ NOT NULL,
    status VARCHAR(16) NOT NULL,  -- SCHEDULED | ACTIVE | CLOSED
    closed_reason VARCHAR(512),
    closed_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE office (
    id UUID PRIMARY KEY,
    type VARCHAR(32) NOT NULL,  -- PRESIDENT | GOVERNOR | ...
    jurisdiction_level VARCHAR(32) NOT NULL,
    jurisdiction_value VARCHAR(128) NOT NULL,
    election_cycle_id UUID NOT NULL REFERENCES election_cycle(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE party (
    id UUID PRIMARY KEY,
    name VARCHAR(128) NOT NULL UNIQUE,
    logo_ref VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

```
### `candidate` (candidate-service)

```sql
CREATE TABLE candidate (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    party_id UUID NOT NULL,
    office_id UUID NOT NULL,
    jurisdiction_value VARCHAR(128),
    photo_ref VARCHAR(512),
    manifesto TEXT,
    status VARCHAR(16) NOT NULL,  -- PENDING | APPROVED | REJECTED
    registered_by_admin_id UUID NOT NULL,
    rejection_reason VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_candidate_office_status ON candidate(office_id, status);

```
### `voter` (voter-service)

```sql
CREATE TABLE voter_profile (
    id UUID PRIMARY KEY,
    user_id UUID,
    app_identity_number VARCHAR(32) NOT NULL UNIQUE,
    registered_state VARCHAR(64) NOT NULL,
    registered_lga VARCHAR(128) NOT NULL,
    registered_ward VARCHAR(128) NOT NULL,
    senatorial_district VARCHAR(128),
    federal_constituency VARCHAR(128),
    verification_status VARCHAR(32) NOT NULL,
    verified_by UUID,
    verified_at TIMESTAMPTZ,
    rejection_reason VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE voter_ballot_status (
    id UUID PRIMARY KEY,
    voter_id UUID NOT NULL,
    election_cycle_id UUID NOT NULL,
    office_id UUID NOT NULL,
    has_voted BOOLEAN NOT NULL DEFAULT false,
    voted_at TIMESTAMPTZ,
    CONSTRAINT uq_voter_office UNIQUE (voter_id, election_cycle_id, office_id)
);

CREATE TABLE lga_mapping (
    lga VARCHAR(128) PRIMARY KEY,
    state VARCHAR(64) NOT NULL,
    senatorial_district VARCHAR(128),
    federal_constituency VARCHAR(128)
);

```
### `ballot` (ballot-service)

```sql
CREATE TABLE votes (
    id UUID PRIMARY KEY,
    election_cycle_id UUID NOT NULL,
    office_id UUID NOT NULL,
    encrypted_choice TEXT NOT NULL,   -- AES-256-GCM ciphertext
    cast_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- NO voter_id, user_id, device_id, ip_address, app_identity_number, candidate_id
-- Verified by VoterUnlinkabilityTest.

CREATE TABLE outbox (
    id UUID PRIMARY KEY,
    payload TEXT NOT NULL,
    topic VARCHAR(128) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at TIMESTAMPTZ
);

CREATE INDEX idx_outbox_unsent ON outbox(sent_at) WHERE sent_at IS NULL;

```
### `tally` (tally-service)

```sql
CREATE TABLE tally_entry (
    id UUID PRIMARY KEY,
    election_cycle_id UUID NOT NULL,
    office_id UUID NOT NULL,
    candidate_id UUID NOT NULL,
    aggregate_count BIGINT NOT NULL,
    sequence_number BIGINT NOT NULL,
    previous_hash CHAR(64) NOT NULL,
    current_hash CHAR(64) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_tally_chain_position UNIQUE (election_cycle_id, office_id, sequence_number)
);

CREATE TABLE processed_ballots (
    ballot_token UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

```
### `notification` (notification-service)

```sql
CREATE TABLE notification_log (
    id UUID PRIMARY KEY,
    recipient VARCHAR(255) NOT NULL,
    type VARCHAR(64) NOT NULL,
    channel VARCHAR(16) NOT NULL,   -- EMAIL | SMS
    status VARCHAR(16) NOT NULL,    -- QUEUED | SENT | FAILED
    error_message VARCHAR(512),
    sent_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

```
### `audit` (audit-service)

```sql
CREATE TABLE audit_log_entry (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL UNIQUE,
    actor_id UUID,
    actor_role VARCHAR(16),
    action_type VARCHAR(64) NOT NULL,
    target_id UUID,
    reason VARCHAR(512),
    metadata JSONB,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_action ON audit_log_entry(action_type, occurred_at DESC);
CREATE INDEX idx_audit_actor ON audit_log_entry(actor_id, occurred_at DESC);


```
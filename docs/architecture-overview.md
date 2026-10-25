# Architecture Overview

**Last updated:** October 2026 (Batch 11.1)
**Scope:** How the system fits together. For per-service details see the individual `batchN-summary.md` files.

## System shape

The Nigerian Political Voting System is a **microservices backend** with an **API Gateway** as the single public entry point, backed by **PostgreSQL** (one database per stateful service), **Redis** (sessions, OTP, rate limits), and **Kafka** (durable async events). A React Native client is planned but not implemented.

The system models six Nigerian election offices (President, Governor, Senator, House of Representatives, Chairman, Councillor) and enforces jurisdiction-aware eligibility: a voter only sees races for the jurisdiction they are registered in.

## Services (11 + common library)

| # | Service | Port | Role | DB? | Kafka producer | Kafka consumer |
|---|---|---|---|---|---|---|
| — | `votingapp-common` | — | Shared enums, DTOs, event records, `NigerianState`, `OfficeType` | No | — | — |
| 1 | `api-gateway` | 8080 | Single entry point, JWT validation, header injection, rate limiting | No | No | No |
| 2 | `identity-service` | 8082 | App Identity Number issuance, internal verify API | `identity` | `identity.issued` | No |
| 3 | `auth-service` | 8083 | Login, JWT issuance, OTP, sessions, recovery, admin assignments, Super Admin seeder | `auth` | `admin.assigned`, `recovery.requested` | `voter.verified` |
| 4 | `election-service` | 8084 | Election cycles, offices, parties, scheduled closure | `election` | `election.status-changed` | No |
| 5 | `candidate-service` | 8085 | Candidate registration (Admin), approval (Super Admin) | `candidate` | `candidate.approved` | No |
| 6 | `voter-service` | 8086 | Voter profiles, verification review queue, turnout stats | `voter` | `voter.verified` | `identity.issued` |
| 7 | `ballot-service` | 8087 | Ballot generation, eligibility, vote casting, AES encryption | `ballot` | `vote.cast` | No |
| 8 | `tally-service` | 8088 | Vote decryption, aggregation, hash-chained tally | `tally` | `tally.updated` | `vote.cast` |
| 9 | `live-results-service` | 8089 | WebSocket/SSE broadcast of aggregate results | No | No | `tally.updated` |
| 10 | `notification-service` | 8090 | Event-driven email (Brevo SMTP) and SMS | `notification` | No | `notification.requested`, `recovery.requested` |
| 11 | `audit-service` | 8091 | Append-only audit log, queryable by Super Admin | `audit` | No | `audit.log`, `admin.assigned`, `candidate.approved`, etc. |

**Note:** `live-results-service` and `api-gateway` intentionally have no database. Live results reads through tally-service; the gateway is stateless.

## Service dependency graph

┌──────────────┐
│ React Native │
│ (future) │
└──────┬───────┘
│ HTTPS
┌──────▼───────┐
│ api-gateway │ :8080
│ (JWT auth) │
└──┬─┬─┬─┬─┬─┬─┘
┌───────────────┘ │ │ │ │ └───────────────┐
│ │ │ │ │ │
┌────────▼────────┐ ┌──────▼─▼─▼─▼──────┐ ┌────────▼────────┐
│ identity-service│ │ auth, election, │ │ live-results, │
│ :8082 │ │ candidate, voter, │ │ notification, │
│ │ │ ballot, tally │ │ audit │
└────────┬────────┘ └────────┬──────────┘ └─────────────────┘
│ │
│ ▼
│ ┌─────────────────────┐
│ │ Infrastructure │
│ │ Postgres, Redis, │
│ │ Kafka │
│ └─────────────────────┘
│
│ (identity.issued → voter.verified → auth)
▼
[Kafka events]

Sync call dependencies (Gateway bypass):
voter → identity (verify at registration)
ballot → voter (confirm jurisdiction and hasVoted)
ballot → election (fetch offices/candidates)
tally → election (office metadata)
candidate → auth (has-scope check)
live-results → tally (REST snapshot fallback)


## Data ownership

Each stateful service **owns its database**. No service directly reads another service's tables. Cross-service references are stored as UUIDs without foreign keys (documented in `docs/architecture-decisions.md`).

| Database | Owned by | Key tables |
|---|---|---|
| `identity` | identity-service | `identity_registration` |
| `auth` | auth-service | `user_account`, `device_session`, `otp_code`, `recovery_request`, `admin_assignment` |
| `election` | election-service | `election_cycle`, `office`, `party` |
| `candidate` | candidate-service | `candidate` |
| `voter` | voter-service | `voter_profile`, `voter_ballot_status`, `lga_mapping` |
| `ballot` | ballot-service | `votes`, `outbox` |
| `tally` | tally-service | `tally_entry`, `processed_ballots` |
| `notification` | notification-service | `notification_log` |
| `audit` | audit-service | `audit_log_entry` |

**`voter_ballot_status`** lives in the `voter` database but is written by `ballot-service` via a direct call to `voter-service`. This is a documented exception (decision D10=A) to preserve atomic one-vote-per-office enforcement.

## Event flow

[identity-service] ──identity.issued──► [voter-service]
│
└──voter.verified──► [auth-service]
│
[auth-service] ──admin.assigned──► [audit-service] │
[auth-service] ──recovery.requested──► [notification-service] │
└──► [audit-service] │
▼
[election-service] ──election.status-changed──► [ballot, live-results]
[candidate-service] ──candidate.approved──► [ballot]
[ballot-service] ──vote.cast──► [tally-service]
[tally-service] ──tally.updated──► [live-results-service]
[any service] ──audit.log──► [audit-service]
[any service] ──notification.requested──► [notification-service]


**Every service that publishes an audit event** (admin actions, security events) writes to `audit.log`. The `audit-service` is the single consumer. **No service publishes individual voter identity or ballot choice on any topic** — this is enforced by the `TopicSubscriptionTest` in notification-service and audit-service.

## Port allocation

| Range | Purpose |
|---|---|
| 8080 | api-gateway (single public entry point) |
| 8082–8086 | Foundational services (identity, auth, election, candidate, voter) |
| 8087–8089 | Voting flow (ballot, tally, live-results) |
| 8090–8091 | Dispatch (notification, audit) |
| 5432, 6379, 9092 | Postgres, Redis, Kafka |
| 29092 | Kafka external listener (host access from Windows) |

Port 8081 is reserved but unused. Port 8085 may conflict with `ScpTrayApp.exe` on Windows — see the README's Windows notes.

## Deployment topologies

### Local development (Docker Compose)

All 14 containers run in one Compose project on a `votingapp_voting-net` bridge network. Services resolve each other by name (`postgres`, `kafka`, `auth-service`). Ports are published to `localhost`.

### Local development (IntelliJ + Docker infra)

Only postgres, redis, kafka run in Docker. Services run from IntelliJ with:
- `SPRING_PROFILES_ACTIVE=dev` (Swagger enabled)
- `KAFKA_BOOTSTRAP_SERVERS=localhost:9092`
- `REDIS_HOST=localhost`
- `JWT_SIGNING_KEY`, `BALLOT_AES_KEY`, `TALLY_AES_KEY` matching `.env`

### Kubernetes (Batch 10.5 — planned)

Docker Desktop's built-in Kubernetes hosts the full stack in a `votingapp` namespace. Manifests for namespace, configmap, secret, three infra statefulsets, eleven service deployments, and one ingress. Healthcheck thresholds include a `startupProbe` allowing up to 5 minutes for Spring Boot initialization.

## What this architecture does NOT claim

See `docs/voting-integrity-limitations.md` for the full list. Summary:
- Not suitable for legally binding public elections.
- Not end-to-end verifiable in the cryptographic sense.
- Not independently audited.
- The hash chain is tamper-evident, not tamper-proof.
- The shared AES key between ballot and tally is a single point of trust.
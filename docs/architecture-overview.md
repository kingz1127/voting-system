---

# 2. `docs/architecture-overview.md`

Replace **`docs/architecture-overview.md`** with the updated version below:

```markdown
# Architecture Overview

**Architecture Model:** 7 Consolidated Services  
**Scope:** Microservices backend topology, data ownership, and event boundaries.

---

## 1. System Shape

The Nigerian Political Voting System is an enterprise-grade backend featuring:
- **API Gateway (8080):** Reverse proxy handling edge security, token validation, rate limiting, and request routing.
- **Microservices Layer:** 6 domain services implementing bounded contexts.
- **Data Persistence:** Dedicated PostgreSQL databases per service domain, Redis caching, and Kafka asynchronous event streaming.

---

## 2. Active Services (7 Services + Common Library)

| Service | Port | Database | Primary Domains |
|---|---|---|---|
| `votingapp-common` | — | None | Shared DTOs, events, Nigerian states, Office types, Kafka topics. |
| **`api-gateway`** | **8080** | None | Route reverse proxy, JWT claim verification, header injection/stripping, Redis rate limiting. |
| **`auth-service`** | **8083** | `auth` | User accounts, credentials, BCrypt hashing, JWT issuance, OTP, session management, Admin scopes, **App Identity Number (AIN) registration, email verification**. |
| **`election-service`** | **8084** | `election` | Election cycles, elective offices, political parties, **candidate nomination, portrait image uploads, Super Admin approvals**. |
| **`voter-service`** | **8086** | `voter` | Voter KYC accreditation, admin review queue, multi-vector fraud/duplicate detection, Nigerian LGA-to-district mappings, turnout metrics. |
| **`ballot-service`** | **8087** | `ballot` | Jurisdiction ballot filtering, atomic vote casting, AES-256-GCM encryption, transactional outbox pattern. |
| **`tally-service`** | **8088** | `tally` | AES vote decryption, processed ballot deduplication, SHA-256 hash-chained audit ledger, **STOMP WebSockets (`/ws`) & REST live results**. |
| **`notification-service`** | **8090** | `notification` | Transactional email delivery (Brevo SMTP), Kafka retry with DLT, **tamper-proof system Audit Log ledger queryable by Super Admin (`/audit`)**. |

---

## 3. Database Ownership

No database is shared across service boundaries. Cross-service entity associations are referenced solely by UUIDs.

| Database | Managing Service | Key Tables |
|---|---|---|
| **`auth`** | `auth-service` | `user_account`, `device_session`, `admin_assignment`, `identity_registration`, `email_verification_token` |
| **`election`** | `election-service` | `election_cycle`, `office`, `party`, `candidate` |
| **`voter`** | `voter-service` | `voter_profile`, `lga_mapping` |
| **`ballot`** | `ballot-service` | `votes`, `voter_ballot_status`, `vote_outbox` |
| **`tally`** | `tally-service` | `tally_entry`, `processed_ballots` |
| **`notification`**| `notification-service` | `notification_log`, `audit_log_entry` |

---

## 4. Communication Architecture

### Synchronous REST (Internal & Client-Facing)
- **Client → Gateway:** HTTPS REST & WSS WebSockets.
- **Gateway → Services:** Proxied HTTP with gateway-verified headers (`X-User-Id`, `X-User-Role`).
- **Internal Service-to-Service:**
    - `ballot-service` → `voter-service`: Verification of voter accreditation & eligibility.
    - `ballot-service` → `election-service`: Fetching elective office parameters.
    - `voter-service` → `auth-service`: Internal AIN cross-validation (`POST /identity/verify` with `X-Service-Token`).
    - `election-service` → `auth-service`: Internal Admin scope verification (`GET /internal/has-scope` with `X-Service-Token`).

### Asynchronous Event Streaming (Kafka)
- **`identity.issued`** (Published by `auth-service`): Informs `voter-service` that an AIN has verified its email.
- **`notification.requested`** (Published across services): Consumed by `notification-service` to deliver emails.
- **`audit.log`** (Published on administrative actions): Consumed by `notification-service` to write to `audit_log_entry`.
- **`vote.cast`** (Published by `ballot-service` outbox): Consumed by `tally-service` to increment aggregate counts.
- **`tally.updated`** (Published by `tally-service`): Triggers internal WebSocket broadcast to connected race watchers.

---

## 5. Security & Isolation Invariants

1. **Strict Vote Confidentiality:** Neither `notification-service` nor the audit ledger ever subscribe to `vote.cast` or `tally.updated`.
2. **Schema Separation:** `ballot-service` isolates `votes` from `voter_ballot_status`. No query can associate an encrypted ballot token with a voter ID.
3. **Idempotent Tallying:** `tally-service` inserts ballot tokens into `processed_ballots` via atomic native queries before computing ledger counts, ensuring at-most-once tallying under network duplicate retries.
# Security Threat Model

**Last updated:** Batch 11.2
**Framework:** STRIDE per asset; attack trees for the highest-risk flows.

## Scope and framing

This document models threats against the deployed system **as designed and built** for local development. It is **not** a claim of production-readiness. Many mitigations are partial or deferred; those are marked explicitly. See `docs/voting-integrity-limitations.md` for the cryptographic limits.

**Do not use this system for legally binding public elections.**

## Assets

| Asset | Where it lives | Sensitivity |
|---|---|---|
| Voter identity (name, DOB, jurisdiction, email) | `identity.identity_registration`, `voter.voter_profile` | High — PII |
| Voter credentials (password hash) | `auth.user_account.password_hash` | High |
| Session tokens | Redis (`device_session` cache), refresh tokens hashed in DB | High |
| Vote choice | `ballot.votes.encrypted_choice` (AES-256-GCM ciphertext) | Critical — must remain secret |
| Voter-to-vote linkage | Deliberately absent — see D5 | Critical — must remain impossible |
| Tally aggregates | `tally.tally_entry`, `live-results` WebSocket | Medium — public but integrity-sensitive |
| Tally hash chain | `tally.tally_entry.previous_hash`/`current_hash` | High — integrity proof |
| Admin assignments | `auth.admin_assignment` | Medium |
| Audit log | `audit.audit_log_entry` | High — append-only record |
| AES shared key | `.env` / K8s Secret | Critical — compromise reveals all votes |
| JWT signing key | `.env` / K8s Secret | Critical — compromise allows token forgery |

## Threat actors

| Actor | Capability | Motivation |
|---|---|---|
| **Unauthenticated internet client** | Can reach the gateway port only | Vote manipulation, enumeration |
| **Authenticated voter** | Has JWT with `role=VOTER` | Vote multiple times, vote in other jurisdictions |
| **Authenticated admin** | Has JWT with `role=ADMIN`, scoped | Register unapproved candidates, approve outside scope |
| **Compromised voter device** | Has valid session token | Impersonate the voter until session is revoked |
| **Insider — read-only DB access** | Can `SELECT` from any table | Attempt to correlate votes to voters |
| **Insider — DBA / operator** | Can `UPDATE`/`DELETE` | Rewrite tally, delete audit rows |
| **Compromised service** | Can call other services with internal headers | Forge identity to downstream services |
| **Kafka attacker** | Can read/write Kafka topics | Read `vote.cast` payloads, inject fake votes |

## STRIDE analysis by component

### API Gateway (8080)

| Threat | Category | Mitigation | Residual risk |
|---|---|---|---|
| Forged JWT | Spoofing | HMAC-SHA256 signature verified; issuer checked; expiry checked | If `JWT_SIGNING_KEY` leaks, all tokens are forgeable |
| Replay of old JWT | Spoofing | Short TTL (15 min) | Replay within TTL is possible if attacker steals token |
| Header injection (`X-User-Id` from client) | Tampering | `HeaderStrippingFilter` removes client-supplied `X-User-*` before JWT filter sets them | If a filter ordering bug bypasses stripping, headers are forgeable |
| Rate-limit bypass | DoS | Redis token-bucket per IP and per user | Distributed attack can exhaust per-IP bucket; per-user limit catches authenticated abuse |
| Direct-to-service bypass | Elevation | In production, only gateway port is published | **In dev, all services are on published ports — bypass is trivial** |
| Endpoint enumeration via Swagger | Info disclosure | Swagger is `dev`-profile only; default is off | `dev` profile exposes `/v3/api-docs` publicly — see limitation |

**Highest risk in this component:** the `JWT_SIGNING_KEY`. If it leaks, the entire authentication model collapses. Rotation requires updating every service's env and invalidating all sessions. Not automated.

### Auth Service (8083)

| Threat | Category | Mitigation | Residual risk |
|---|---|---|---|
| Credential brute force | Spoofing | Rate limiting at gateway (10 login/min per IP) + password hashing (BCrypt) | Slow but possible from many IPs |
| Password hash theft | Info disclosure | BCrypt cost factor ≥ 12; hashes stored only in `user_account` | If DB leaks, offline crack is expensive but possible for weak passwords |
| OTP brute force | Spoofing | 6-digit code, TTL 5 min, max 5 attempts per code | 1-in-200,000 chance per guess |
| Session fixation | Spoofing | Server-issued refresh tokens; single-device enforcement | User bypassing "log out other device" is possible |
| Refresh-token theft | Spoofing | Refresh tokens stored hashed server-side; revocable | If a token is stolen and refreshed before revocation, access is granted |
| Super Admin seeder password in logs | Info disclosure | Password printed once to log; rotate after first login | Logs may be shipped to a log aggregator that is less protected than the DB |
| Admin scope forgery | Elevation | Scope checked via `auth-service` call from candidate-service; fail-closed if auth-service unreachable | If gateway can be bypassed and headers forged, scope check can be faked at downstream services |

**Highest risk:** Super Admin seeder password in logs (operational). Documented in README and D19.

### Identity Service (8082)

| Threat | Category | Mitigation | Residual risk |
|---|---|---|---|
| Duplicate identity (one person, multiple AINs) | Spoofing | Duplicate detection on `(full_name, year_of_birth, selfie)` — basic matching only | Not robust against a determined attacker changing details |
| Underage registration | Tampering | Server-side age gate (≥18) based on `year_of_birth` | Year-only DOB means ±1 year error possible; documented |
| Selfie spoofing (photo-of-a-photo) | Spoofing | Facial verification not implemented — routes to `MANUAL_REVIEW` | Human reviewer is the only defense |
| Identity data theft | Info disclosure | Minimal fields stored; no raw biometrics | If `identity` DB leaks, PII is exposed |
| `/identity/verify` exposed publicly | Elevation | Gateway blocks `/identity/verify` (404) | In dev, direct call to 8082 bypasses gateway block; requires `X-Service-Token` |

**Highest risk:** selfie spoofing. The system relies on human review. Documented as D13.

### Voter Service (8086)

| Threat | Category | Mitigation | Residual risk |
|---|---|---|---|
| Jurisdiction manipulation to vote in another race | Tampering | Jurisdiction locked at verification; no casual edit endpoint | A "change address" flow is planned but not implemented |
| Voter profile theft | Info disclosure | Reads require JWT with matching `X-User-Id` | If a session is stolen, the attacker reads the voter's own profile only |
| `voter_ballot_status` tampered to allow double-vote | Tampering | Written only by voter-service via authenticated call from ballot-service | If an attacker can call voter-service directly with forged headers, they can reset `has_voted` |
| Turnout stats leak | Info disclosure | Aggregate only, no per-voter data | Timing analysis could correlate turnout with known population |

**Highest risk:** the `voter_ballot_status` write path. It's the one-vote enforcement, and it lives in a service that accepts internal headers.

### Ballot Service (8087)

| Threat | Category | Mitigation | Residual risk |
|---|---|---|---|
| Double vote via race condition | Tampering | DB unique constraint on `(voter_id, election_cycle_id, office_id)` in `voter_ballot_status` | Verified by `VoteCastingConcurrencyTest` (100 concurrent, 1 succeeds) |
| Vote-to-voter correlation via DB | Info disclosure | `votes` has no voter identity column; no FK to `voter_ballot_status` | Verified by `VoterUnlinkabilityTest` |
| Ciphertext tampering | Tampering | AES-256-GCM authentication tag; wrong-key or tampered-ciphertext fails decryption | If the ciphertext is replayed as a different vote, it still fails — but a replayed valid ciphertext is accepted as a duplicate (tally idempotency catches it) |
| Ballot response leaks candidate list outside jurisdiction | Info disclosure | `EligibilityCheckService` filters by jurisdiction before response | If jurisdiction check has a bug, response leaks — covered by `EligibilityCheckServiceTest` |
| AES key leak | Info disclosure | `.env` is gitignored; production uses K8s Secret | **If AES key leaks, all votes are decryptable. This is the system's single biggest cryptographic risk — see D6** |
| Forged headers to bypass voter identity | Elevation | Gateway strips and sets `X-User-Id` | In dev, direct calls to 8087 with forged headers bypass voter identity — but they still can't vote twice due to the DB constraint |

**Highest risk:** the AES key. Documented as a fundamental limitation.

### Tally Service (8088)

| Threat | Category | Mitigation | Residual risk |
|---|---|---|---|
| Duplicate event inflates counts | Tampering | `processed_ballots` unique constraint; idempotent processing | Verified by `TallyIdempotencyUnderConcurrencyTest` |
| Hash chain tampering | Repudiation | Chain hash covers every prior entry | A DBA who rewrites the entire chain is not detected without external checkpoints |
| Decryption failure on vote.cast | DoS | Fails closed — event is retried; no dead-letter queue | A malformed event that fails decryption will retry indefinitely |
| Aggregate leaks individual vote | Info disclosure | `TallyUpdatedEvent` and REST responses contain only aggregates | If a tally has 1 vote, the count reveals that vote — **but the voter is still anonymous** |
| Direct DB rewrite by operator | Tampering | No DB-level enforcement; app-only | Documented limitation |

**Highest risk:** DBA chain rewrite. Mitigation is external checkpoints (not implemented).

### Live Results Service (8089)

| Threat | Category | Mitigation | Residual risk |
|---|---|---|---|
| Broadcast of individual vote | Info disclosure | Only `TallyUpdatedEvent` consumed; event contains aggregates | Verified by `TopicSubscriptionTest` on upstream |
| WebSocket auth bypass | Spoofing | WebSocket endpoint is public (aggregate data is public info) | None — public results are the design |
| Stale results during outage | Integrity | No caching; every broadcast reflects the latest tally entry | If tally is down, live-results shows the last known state (not an error) |

**Highest risk:** none identified — the service is intentionally public and aggregate-only.

### Notification Service (8090)

| Threat | Category | Mitigation | Residual risk |
|---|---|---|---|
| OTP in notification body persisted | Info disclosure | Only metadata (`recipient`, `type`, `status`) is stored; body assembled at send time and never persisted | Logs could contain the body if the provider logs request bodies — Brevo does not by default, but verify |
| Email template injection | Tampering | Template data is `Map<String, String>` with typed values | A malicious admin could inject content into an email template if templates were user-editable; they are not |
| Notification flooding | DoS | Rate-limited upstream by auth-service | If auth-service is bypassed, direct calls could flood; no per-recipient rate limit |
| SMTP credential theft | Info disclosure | `BREVO_SMTP_PASSWORD` in `.env`/Secret | Brevo rotation requires regenerating the SMTP key in the Brevo dashboard |
| Consuming `vote.cast` | Info disclosure | Forbidden subscription — enforced by `TopicSubscriptionTest` | Build fails if violated |

**Highest risk:** SMTP credentials. If leaked, attacker can send email from your domain.

### Audit Service (8091)

| Threat | Category | Mitigation | Residual risk |
|---|---|---|---|
| Audit log tampering | Repudiation | Application-level append-only (repository has no update/delete) | A DBA with write access can modify rows; production should grant INSERT+SELECT only |
| Audit log deletion | Repudiation | Same | Same |
| Sensitive data in `metadata` | Info disclosure | Reviewed per event type; no vote selections, no ballot tokens, no OTPs | Not yet enforced by automated test |
| Audit log query by non-admin | Elevation | `GET /audit` requires `SUPER_ADMIN` (gateway + service) | If gateway is bypassed and headers are forged, `GET /audit` is accessible |
| Consuming `vote.cast` | Info disclosure | Forbidden subscription — enforced by `TopicSubscriptionTest` | Build fails if violated |

**Highest risk:** `metadata` field contents. If a bug logs `vote.cast` payload in `metadata`, that's a breach.

### Infrastructure (Postgres, Redis, Kafka)

| Threat | Category | Mitigation | Residual risk |
|---|---|---|---|
| Postgres direct access | Info disclosure / Tampering | Only exposed on `localhost:5432` in dev; production would use K8s internal Service | Anyone on the host can `psql` with the password from `.env` |
| Redis direct access | Tampering | `localhost:6379`; no password | Anyone on the host can flush sessions |
| Kafka direct access | Info disclosure / Tampering | `localhost:9092`; `vote.cast` payloads are ciphertext | Anyone on the host can read `vote.cast` (but ciphertext), can inject fake events (mitigated by `processed_ballots` unique constraint — fake events with new `ballot_token` would be counted!) |
| Kafka topic enumeration | Info disclosure | No auth on Kafka | Anyone on host can list topics |

**Highest risk:** unauthenticated Kafka in dev. Fake `vote.cast` events with valid `encrypted_choice` ciphertext (if the attacker knows a candidate ID and AES key) would be counted. In production, Kafka must be network-isolated and client-authenticated.

## Attack trees — two highest-risk flows

### Attack tree 1: Cast a fraudulent vote

Goal: increase a candidate's tally by one without a legitimate vote
├── A. Obtain a voter session
│ ├── A1. Steal a voter's JWT (phishing, malware, device theft)
│ │ └── Mitigation: short TTL, single-device, device fingerprint
│ └── A2. Forge a JWT (need JWT_SIGNING_KEY)
│ └── Mitigation: key never leaves services; .env gitignored
├── B. Reach ballot-service directly, bypassing gateway
│ ├── B1. Forge X-User-Id + X-User-Role headers
│ │ └── Mitigation: only in dev — production gateway strips and sets
│ └── B2. Use a valid session but bypass voter identity check
│ └── Mitigation: ballot checks voter_ballot_status via voter-service
├── C. Craft a valid vote.cast event to Kafka directly
│ ├── C1. Need AES key to encrypt a valid ciphertext
│ │ └── Mitigation: AES key in .env/K8s Secret; treated as critical
│ └── C2. Need a fresh ballot_token to avoid processed_ballots dedup
│ └── No mitigation: fake event with new token is counted
│ (but requires C1 — cannot proceed without AES key)
└── D. Reset voter_ballot_status to allow double vote
├── D1. Call voter-service directly with forged headers
│ └── Mitigation: only in dev; gateway strips in production
└── D2. SQL access to voter DB
└── Mitigation: no DB access outside the container


**The single point of defense against fraudulent votes is the AES key.** If it leaks, an attacker with host access to Kafka can inject valid ciphertexts. This is why the shared-key design (D6) is documented as the system's fundamental cryptographic limitation.

### Attack tree 2: Deanonymize a vote

Goal: link a voter to their vote
├── A. Read votes table directly
│ ├── A1. Attempt to join votes to voter_ballot_status
│ │ └── Mitigation: no foreign key, no shared column (verified by test)
│ └── A2. Attempt to correlate by timestamp
│ └── Mitigation: timestamps are at second granularity — many votes per second
│ (but a small election could have 1 vote per second, making correlation possible)
├── B. Read Kafka vote.cast
│ ├── B1. Payload contains ciphertext + ballot_token, no voter identity
│ │ └── Mitigation: verified by VoteCastEventTest
│ └── B2. Correlate ballot_token with voter via outbox
│ └── No mitigation: outbox row and vote row are in the same DB transaction.
│ An attacker with DB read access can see which vote was inserted when, but still cannot link to a voter.
├── C. Compromise ballot-service while it processes a vote
│ ├── C1. Memory dump during vote casting
│ │ └── No mitigation: if the attacker has process access, they see the plaintext choice.
│ └── C2. Timing side-channel on voter_ballot_status write
│ └── Mitigation: timing is at DB level, not user-observable
└── D. Compromise tally-service (has AES key)
├── D1. Decrypt all votes
│ └── No mitigation: this is the shared-key limitation
└── D2. Link decrypted choice to voter
└── Mitigation: tally has no voter identity either — decryption gives candidate_id, not voter


**Timing correlation (A2)** is the most realistic partial attack. In a small election where votes are spread minutes apart, a DB reader could correlate "vote inserted at 14:03:12" with "voter X was the only active session at 14:03". Mitigations:
- Vote timestamps could be rounded (e.g., to the nearest minute)
- Batching: collect votes for 60 seconds, then insert them all in random order
- Neither is implemented; documented as a limitation.

## Highest-priority mitigations for production

If this project were to move beyond a demo, the following would be required in priority order:

1. **Replace shared AES key with asymmetric encryption** (RSA-OAEP for the data key, AES for the payload). Ballot encrypts with public key; only tally has private key. This removes the D6 limitation.
2. **Enable mTLS between services.** Currently downstream services trust headers; mTLS would cryptographically prove service identity.
3. **Kafka authentication and authorization.** SASL/SCRAM or mTLS. Currently Kafka is unauthenticated on `localhost:9092`.
4. **Move `JWT_SIGNING_KEY` to a secrets manager.** Rotation must invalidate all sessions gracefully.
5. **Database role separation.** App user has INSERT+SELECT only on `audit` and `votes`. No UPDATE on `tally_entry`.
6. **Rate-limit per authenticated user everywhere**, not just login.
7. **Timestamp rounding or batching on `votes`** to reduce timing correlation.
8. **Dead-letter queue** for failed `vote.cast` processing.
9. **Independent hash-chain checkpoints.** Publish chain tip to an external log.
10. **Penetration test** against the full stack before any real-world use.

Each of these is a documented limitation. None is a bug — they are scope decisions for a personal project.

## What this document does NOT cover

- Client-side (React Native) threats — the client doesn't exist yet.
- Legal and regulatory threats (NDPA compliance) — see `docs/privacy-and-retention.md`.
- Supply-chain attacks on dependencies — no SBOM or signed images.
- Physical security of the deployment host — out of scope.
# Requirements Traceability

**Last updated:** Batch 11.1
**Purpose:** Map every stated requirement from the source docs to where it's implemented and where it's tested. No requirement is "assumed done" without a test reference.

Legend:
- ✅ Implemented and tested
- 🟡 Implemented, not fully tested (test coverage gap documented)
- 🔵 Implemented, tested with a caveat
- ⬜ Not implemented (documented limitation)

## Core goals (Product doc §1)

| Requirement | Target service | Status | Test / Evidence |
|---|---|---|---|
| Verifiable, tamper-evident voting with strong voter authentication | ballot, tally | ✅ | `HashChainEndToEndTest`, `TallyIdempotencyUnderConcurrencyTest`, `VoteCastingConcurrencyTest` |
| Jurisdiction-aware ballots — voter only sees races for their registered jurisdiction | ballot | ✅ | `EligibilityCheckServiceTest` (6 office types × correct jurisdiction) |
| Real-time, privacy-preserving transparency — live aggregate results, never individual votes | live-results, tally | ✅ | `TopicSubscriptionTest` (no `vote.cast` subscriber), `TallyResultControllerTest` |
| Role-based administration (Super Admin, Admin, Voter) | auth, gateway | ✅ | `AuthServiceTest` (100 tests including role checks), gateway `PublicPathsTest` |
| Strong account security: single active device, biometric-backed recovery, rate limiting | auth | 🟡 | Single-device session: `DeviceSessionServiceTest`. Recovery flows: `RecoveryServiceTest`. Biometric: documented as not implemented. Rate limiting: `RateLimitServiceTest` |
| Age gate (≥18) | identity | ✅ | `AgeValidatorTest` |
| Duplicate identity detection | identity | ✅ | `DuplicateDetectionServiceTest` |
| Jurisdiction locked at verification, not re-derived at vote time | voter, ballot | ✅ | `VerificationReviewServiceTest`, `EligibilityCheckServiceTest` |
| One vote per office (atomic, DB-enforced) | ballot, voter | ✅ | `VoteCastingConcurrencyTest` (100 concurrent, exactly 1 succeeds) |
| Vote unlinkability (no DB column or FK links voter to vote) | ballot | ✅ | `VoterUnlinkabilityTest` — fails build if any forbidden column appears |
| Vote confidentiality (choice stored only as ciphertext) | ballot, tally | 🟡 | `VoteEncryptionServiceTest` (round-trip, tamper detection, wrong-key rejection). Caveat: shared AES key (D6). |
| Hash-chained tally | tally | ✅ | `HashChainServiceImplTest` (8 tests), `HashChainEndToEndTest` |
| Tally idempotency under concurrent duplicate delivery | tally | ✅ | `TallyIdempotencyUnderConcurrencyTest` |
| Election scheduling with auto-close | election | ✅ | `ElectionCloseJobTest` |
| Force-close with mandatory reason | election | ✅ | `ElectionCycleControllerTest` |
| Candidate registration by Admin (scoped), approval by Super Admin | candidate | ✅ | `CandidateServiceTest`, `CandidateApprovalServiceTest` |
| Audit log append-only | audit | ✅ | `AuditLogEntryRepositoryTest` (no update/delete methods exposed) |
| Notification never consumes vote topics | notification | ✅ | `TopicSubscriptionTest` — fails build if `vote.cast` or `tally.updated` subscribed |
| Audit never consumes vote topics | audit | ✅ | `TopicSubscriptionTest` |

## Security and authentication (Product doc §6)

| Requirement | Target service | Status | Evidence |
|---|---|---|---|
| Registration does not grant login access | auth | ✅ | `VoterRegistrationServiceTest` (PENDING_VERIFICATION cannot log in) |
| Voter ID issued on approval | auth | ✅ | `RegistrationControllerTest` |
| Login requires Voter ID + password | auth | ✅ | `AuthControllerTest` |
| Single active device per account | auth | 🟡 | `DeviceSessionServiceTest` — enforces one session per user; biometric step is documented as not implemented |
| JWT refresh token rotation | auth | ✅ | `TokenServiceTest` |
| Refresh tokens stored server-side (Redis) | auth | ✅ | `DeviceSessionServiceTest` |
| Rate limiting at gateway | gateway | ✅ | `RateLimitFilterTest` |
| Session revocation | auth | ✅ | `AuthServiceTest` |
| Recovery cooling-off period | auth | ✅ | `RecoveryServiceTest` |
| Device biometric prompt | mobile (future) | ⬜ | Not implemented — documented |
| Facial identity verification | identity | ⬜ | Not implemented — documented (`MANUAL_REVIEW` for every match) |
| Email OTP | auth, notification | ✅ | `OtpServiceTest`, `EmailServiceTest` |
| HTTPS everywhere | deployment | ⬜ | Not implemented in local dev; would be configured at gateway in production |

## Inter-service communication (Architecture doc §4)

| Requirement | Target | Status | Evidence |
|---|---|---|---|
| Kafka topics per the documented list | all producers | ✅ | See `docs/event-contracts.md` |
| No voter identity in `vote.cast` | ballot | ✅ | `VoteCastEventTest` in `votingapp-common` |
| Synchronous REST for the documented calls | various | ✅ | `ElectionServiceClientTest`, `VoterServiceClientTest`, `IdentityServiceClientTest` |
| Fail-closed cross-service clients | candidate, ballot, voter | ✅ | `AuthServiceClientTest` (returns false on timeout), `IdentityServiceClientTest` |

## API documentation (Swagger)

| Requirement | Status | Evidence |
|---|---|---|
| Springdoc configured on every REST service | ✅ | `pom.xml` includes `springdoc-openapi-starter-webmvc-ui` |
| `dev` profile enables Swagger | ✅ | `application.yml` — disabled in default, enabled in dev |
| `/v3/api-docs` accessible through the gateway | ✅ | `PublicPaths` — `path.endsWith("/v3/api-docs")` |
| Aggregated Swagger UI at gateway | ✅ | `http://localhost:8080/webjars/swagger-ui/index.html` |
| GlobalExceptionHandler `@Hidden` from springdoc | ✅ | `@Hidden` on class and methods |
| Swagger disabled in default profile | ✅ | `springdoc.api-docs.enabled: false` in default; `true` in dev |

## Infrastructure

| Requirement | Status | Evidence |
|---|---|---|
| Dockerfile per service | ✅ | 12 Dockerfiles (including `votingapp-common`, which is a library with no runtime) |
| Docker Compose with 14 containers | ✅ | `docker compose ps` shows all healthy |
| Healthchecks on every service | ✅ | `docker-compose.yml` uses `wget` against `/actuator/health`; Kafka uses bash TCP probe |
| PostgreSQL, Redis, Kafka in Docker | ✅ | 3 infra containers running |
| Kubernetes manifests | 🔵 | Manifests written for Batch 10.5; full deployment verification deferred |
| Super Admin seeder | ✅ | `AdminSeeder` class in auth-service; documented in README |

## Documented limitations (not requirements — explicit non-goals)

These are documented in the README and elsewhere. They are **not bugs** — they are deliberate scope decisions:

- No end-to-end verifiability in the cryptographic sense.
- No coercion resistance.
- No independent verification of tally by a third party (hash chain export exists, but no public verification service).
- No biometric authentication on the client.
- No facial matching — `MANUAL_REVIEW` only.
- Shared AES key between ballot and tally.
- Hash chain is tamper-evident, not tamper-proof (external checkpoints needed for that).
- No dead-letter handling for stuck `vote.cast` events.
- No per-admin scope enforcement at the application layer (only at the gateway).
- `votedCount` in `/voters/stats` is always 0 — `VoterBallotStatus` deferred to a later batch.
- `GET /ballot/me` returns offices but not candidate lists — `CandidateServiceClient` not implemented.

## Requirements that are "complete" but have partial test coverage

| Area | What's tested | What's not |
|---|---|---|
| Vote encryption | Round-trip, IV uniqueness, tamper detection, wrong-key rejection | Full end-to-end: vote → encrypt → Kafka → decrypt → count (covered by `EndToEndVotePipelineTest` in tally) |
| Kafka event flow | `OutboxPublisherTest` (ballot), `EndToEndVotePipelineTest` (tally) | Cross-service integration test with real Kafka brokers (Testcontainers cover this per service, but not the whole flow) |
| Auth token lifecycle | Individual token operations (issue, refresh, revoke) | Full session lifecycle with Redis failover |
| Gateway routing | `PublicPathsTest`, `RateLimitFilterTest` | End-to-end request through gateway → service → back |

## Decision log cross-reference

Every documented decision (D1–D19 in `docs/architecture-decisions.md`) is reflected in this traceability table. No decision is "implemented" without a corresponding row here.
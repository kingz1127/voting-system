# Architecture Decisions

Chronological log of decisions that shape the system. Each entry: **what** was decided, **why**, **what alternatives were considered**, and **what the consequences are**.

---

## D1 — Monorepo with Maven aggregator

**Decision:** All 12 backend modules live in one Git repository, sharing a parent POM (`votingapp-parent`). Each service is a Maven module. `votingapp-common` is a shared library module built first.

**Why:** Single build command (`mvn install`) builds everything. Version management is centralized in the parent POM's `dependencyManagement`. Shared enums and event records cannot drift between services because they live in one module.

**Alternatives considered:**
- Multi-repo with `votingapp-common` published to a private Maven repo — rejected: too much infrastructure overhead for a personal project.
- Copying enums into each service — rejected: drift is inevitable.

**Consequence:** Docker builds must copy all 12 POMs into the build context, even when building one service. This is why every Dockerfile has 12 `COPY */pom.xml` lines.

---

## D2 — One database per stateful service

**Decision:** Each of the 9 stateful services has its own PostgreSQL database (`identity`, `auth`, `election`, `candidate`, `voter`, `ballot`, `tally`, `notification`, `audit`). No cross-database foreign keys. Cross-service references are stored as UUIDs.

**Why:** Preserves true service boundaries. A schema change in `election` cannot break `ballot`. Each service can be scaled or migrated independently.

**Alternatives considered:**
- Shared database with one schema per service — rejected: logical separation without physical enforcement is too easy to violate accidentally.
- Direct database-to-database reads — rejected: creates tight coupling; a service's internal schema becomes a public contract.

**Consequence:** Referential integrity across services is application-level, not database-level. `candidate.office_id` can reference a non-existent office if election-service deletes one. This is accepted because deletion of election data is not supported (elections are force-closed, not deleted).

---

## D3 — Kafka for async, REST for sync

**Decision:** Services communicate synchronously via REST when a request-response answer is needed *now* (e.g., ballot-service needs to know if the voter has already voted). Asynchronous events flow through Kafka when eventual consistency is acceptable (e.g., audit log, notification dispatch).

**Why:** Sync REST is simpler to reason about for strict consistency requirements. Kafka is durable and decoupled for fire-and-forget events.

**Alternatives considered:**
- All async via Kafka — rejected: vote casting needs to know immediately if the vote was accepted; async with retries is too complex.
- All sync via REST — rejected: audit and notification would couple their availability to the producer's. If notification-service is down, auth-service should not block.

**Consequence:** Both communication styles coexist. Tests must cover both.

---

## D4 — Gateway-header authentication

**Decision:** Only the API Gateway validates JWTs. Downstream services trust `X-User-Id` and `X-User-Role` headers, which the gateway sets after stripping client-supplied values.

**Why:** Centralizes authentication in one place. Downstream services don't need a full JWT library.

**Alternatives considered:**
- Each service validates JWTs — rejected: duplicated logic, different bugs in different services.
- mTLS between services — deferred to a future production hardening pass. Out of scope for the project's current form.

**Consequence:** **In development, bypassing the gateway (calling services directly on their exposed ports) allows header forgery.** This is documented in the README. In production, only the gateway port would be published.

---

## D5 — Vote secrecy via separation of `votes` and `voter_ballot_status`

**Decision:** The `votes` table (in ballot-service) stores `encrypted_choice` only — no voter identity, no candidate identity. The `voter_ballot_status` table (written via voter-service) tracks "has this voter voted for this office." **No foreign key links the two tables.**

**Why:** A breach of one table cannot deanonymize a vote. If an attacker gets `votes`, they see ciphertext with no owner. If they get `voter_ballot_status`, they see who voted but not what they voted for.

**Alternatives considered:**
- Single `votes` table with voter_id and candidate_id — rejected: any DB breach reveals the full vote-by-voter record.
- Link table with a token — rejected: the token becomes a join key.

**Consequence:** Tally-service must decrypt each vote to count it. This requires the AES key to be present in tally-service — see D6.

**Verified by:** `VoterUnlinkabilityTest` in ballot-service fails the build if any of these columns or links are added.

---

## D6 — Shared AES key between ballot-service and tally-service

**Decision:** Ballot-service encrypts votes with `BALLOT_AES_KEY`. Tally-service decrypts them with `TALLY_AES_KEY`. The two keys must be byte-identical.

**Why:** This is the simplest design that works. The alternative (asymmetric encryption: ballot encrypts with a public key, only tally has the private key) is more secure but requires redesigning the encryption flow and re-encrypting any existing votes.

**Alternatives considered:**
- RSA-OAEP for vote encryption — deferred: it's the correct production answer, but it's a larger change than this project's scope supports.
- KMS-based envelope encryption — deferred: requires external infrastructure.

**Consequence:** The AES key is a single point of trust. Compromise of either ballot-service or tally-service reveals all votes. This is documented as a **fundamental limitation** in `docs/voting-integrity-limitations.md` and in the README.

---

## D7 — Hash chain for tamper-evident tally

**Decision:** Every tally entry includes a `previous_hash` (hash of the prior entry) and `current_hash` (SHA-256 of this entry's content + `previous_hash`). Any retroactive modification breaks the chain.

**Why:** Detects unauthorized modifications without requiring a blockchain or consensus protocol. A pure append-only table has no integrity guarantee; a hash chain does.

**Alternatives considered:**
- Append-only table with no chain — rejected: no integrity guarantee.
- Full blockchain — rejected: vastly over-engineered for a personal project.

**Consequence:** Every tally operation touches the last entry in the chain. The chain is per `(election_cycle_id, office_id)` — different offices have independent chains.

**Limitation:** A privileged operator who rewrites the entire chain from the first entry forward would not be detected by the chain alone. External checkpoints (signed exports published in a public log) are needed. Documented as a limitation.

---

## D8 — Vote cast uses transactional outbox

**Decision:** When ballot-service accepts a vote, it writes both the vote and an outbox row in the same database transaction. A separate publisher process polls the outbox and publishes to Kafka.

**Why:** Without the outbox, a vote could be committed to the database but lost between commit and Kafka publish. The outbox guarantees at-least-once delivery.

**Alternatives considered:**
- Publish to Kafka before commit — rejected: if the commit fails, a phantom vote was published.
- Publish without an outbox — rejected: silently loses votes.

**Consequence:** The tally-service must be idempotent (see D9). It will occasionally receive duplicate `vote.cast` events.

---

## D9 — Idempotent tally via `processed_ballots`

**Decision:** Every `vote.cast` event carries a `ballot_token` (random UUID, unrelated to voter identity). Before counting, tally-service inserts the token into `processed_ballots` (primary key). If the insert succeeds, the vote is counted. If it fails with a constraint violation, the event is a redelivery and is ignored.

**Why:** Kafka delivers at-least-once. Duplicate processing would inflate vote counts.

**Alternatives considered:**
- Kafka transactions with exactly-once — rejected: complex, needs a transactional consumer, and doesn't guarantee exactly-once against DB failures.

**Verified by:** `TallyIdempotencyUnderConcurrencyTest` — 10 threads processing the same event, exactly one counts.

---

## D10 — `voter_ballot_status` in the voter database

**Decision:** The one-vote-per-office enforcement table lives in the `voter` database, not `ballot`. It is written by voter-service via a dedicated API call from ballot-service.

**Why:** Alternative was to put it in `ballot` alongside `votes`. But `votes` is deliberately identity-free; putting the enforcement table there would require it to know the voter — breaking the separation.

**Alternatives considered:**
- `voter_ballot_status` in ballot DB with voter_id — rejected: it would be one row away from linking the vote.
- Distributed lock (Redis) — rejected: not durable, and the atomic DB constraint is stronger.

**Consequence:** ballot-service makes a synchronous call to voter-service when casting a vote. If voter-service is down, votes cannot be cast. This is accepted — voter-service is a critical dependency.

**Verified by:** `VoteCastingConcurrencyTest` — 100 concurrent inserts on `voter_ballot_status`, exactly one succeeds.

---

## D11 — No identity in `vote.cast` events

**Decision:** The `VoteCastEvent` Kafka payload contains: `ballotToken`, `electionCycleId`, `officeId`, `encryptedChoice`, `castAt`. It **must not** contain `voterId`, `deviceId`, `appIdentityNumber`, `userId`, `ipAddress`, or `voterEmail`.

**Why:** Even if Kafka is compromised, individual votes cannot be linked to voters.

**Verified by:** `VoteCastEventTest` in `votingapp-common` — fails the build if any forbidden field is added to the event class.

---

## D12 — Notification and Audit must not consume vote topics

**Decision:** Neither `notification-service` nor `audit-service` may subscribe to `vote.cast` or `tally.updated`.

**Why:** Even aggregate data on those topics can leak. Notification should never be triggered by a vote (no "you voted for X" emails). Audit should record admin actions, not voting behavior.

**Verified by:** `TopicSubscriptionTest` in both modules — scans every `@KafkaListener` on the classpath, fails the build if any subscribes to a forbidden topic.

---

## D13 — Facial verification returns `MANUAL_REVIEW`

**Decision:** `identity-service` does not attempt automated facial comparison. Every name-matching identity check returns `MANUAL_REVIEW`, routing to a human reviewer.

**Why:** Automated facial matching requires a third-party provider (AWS Rekognition, Azure Face API) and involves biometric data handling that is out of scope for this project.

**Consequence:** The registration flow has a manual step. For a demo, this is fine. For real use, it's a limitation (documented).

---

## D14 — Election closure via scheduled job + force-close

**Decision:** `election-service` runs a `@Scheduled` job that transitions `ACTIVE` elections to `CLOSED` at their configured end time. Additionally, a Super Admin can force-close via `POST /elections/{id}/force-close` (with mandatory reason).

**Why:** Both mechanisms are needed. Scheduled closure prevents an election from staying open if the admin is asleep. Force-close handles the case where an election must end early.

**Consequence:** The scheduled job is a single point of failure — if election-service is down at the closure time, the election stays ACTIVE until election-service restarts. This is acceptable for a demo but would need a distributed scheduler (Quartz, K8s CronJob) in production.

---

## D15 — `depends_on: service_healthy` in Docker Compose

**Decision:** Every service's Docker Compose entry uses `depends_on` with `condition: service_healthy` on postgres, redis, and kafka (plus upstream services where appropriate).

**Why:** Prevents Spring Boot services from starting before their dependencies are ready, which would cause them to crash-loop.

**Consequence:** Startup order is strictly enforced by Compose. The total time-to-fully-healthy is 4–6 minutes on first run. Subsequent runs are faster because the infra containers stay up.

---

## D16 — Kafka KRaft mode, no Zookeeper

**Decision:** Apache Kafka 3.9 runs in KRaft mode (no Zookeeper).

**Why:** Zookeeper is deprecated in Kafka 3.x and removed in 4.0. KRaft is the future.

**Consequence:** The `.env` must set `KAFKA_LISTENER_SECURITY_PROTOCOL_MAP` to include `CONTROLLER:PLAINTEXT`, or the broker fails to start with `No security protocol defined for listener CONTROLLER`. This was a bug during Batch 10.2 — documented in the troubleshooting guide.

---

## D17 — Docker Desktop Kubernetes for 10.5

**Decision:** Target Docker Desktop's built-in Kubernetes (kind provisioner) for the 10.5 manifests, not Minikube or a cloud cluster.

**Why:** It's already installed and running. No extra tooling to install. Fits the project's scope.

**Alternatives considered:**
- Minikube — rejected: extra install, no benefit for a single-node demo.
- Cloud cluster — rejected: costs money, needs cloud-specific configuration.

**Consequence:** Manifests are written for single-node deployment. Cloud deployment would need modification (LoadBalancer services, cloud storage classes).

---

## D18 — Plain K8s Secrets for Batch 10.5

**Decision:** Secrets are stored as base64-encoded `Secret` resources in the manifests, not Sealed Secrets or External Secrets.

**Why:** Simplest setup for a personal project. Sealed Secrets would require installing a controller and a CLI.

**Consequence:** Secrets are readable by anyone with `kubectl get secret -n votingapp -o yaml`. For a demo, this is acceptable. Production would use Sealed Secrets or a vault. Documented.

---

## D19 — Super Admin seeder on first startup

**Decision:** `auth-service` seeds a Super Admin account on startup if none exists. Password is randomly generated and printed to logs.

**Why:** Solves the bootstrapping problem — without a Super Admin, no one can assign Admins, approve candidates, or query audit.

**Alternatives considered:**
- Manual DB insert — rejected: error-prone, requires knowledge of the schema.
- Environment-variable-driven creation on a flag — more complex than the seeder; also risks creating multiple accounts on restart.

**Consequence:** The password is printed to the log, which persists in the container. Rotate it immediately after first login. For production, use a secure secret input and force password change on first login.
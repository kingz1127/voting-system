# Batch 7 Summary — Tally Service

**Date:** October 2026
**Status:** Complete

## What was built

**tally-service** (port 8088) — consumes `vote.cast` events from Kafka,
decrypts the vote choice, aggregates counts per candidate, and maintains a
tamper-evident hash chain. Also provides REST endpoints for querying
current tallies and exporting the chain for independent verification.

Endpoints:
- `GET /tally/{officeId}?electionCycleId=...` — current aggregate tally
- `GET /tally/{officeId}/export?electionCycleId=...` — full hash-chained
  history for external verification

## Key design decisions

**D18=A — Shared AES key between ballot-service and tally-service.**

Ballot-service encrypts each vote choice with AES-256-GCM. Tally-service
needs to decrypt it to know which candidate was chosen. Both services
therefore hold the same AES key (`BALLOT_AES_KEY == TALLY_AES_KEY`).

This is the simplest correct design for a symmetric-encryption system,
but it makes the key a single point of trust for vote confidentiality:
a compromise of either service reveals all votes. The alternatives
considered (asymmetric encryption with ballot-only public key + tally-only
private key; or decryption only in an offline opening ceremony) are more
secure but require redesigning the Batch 6 encryption and either
re-encrypting existing votes or changing the product shape. Recorded as
a documented limitation. The production-grade fix is a KMS or hybrid
RSA-OAEP + AES design. Neither is in scope for this project.

**Hash chain.**

Every accepted vote creates a new `tally_entry` row. Each row's
`current_hash` is SHA-256 of:

    election_cycle_id || "|" ||
    office_id         || "|" ||
    candidate_id      || "|" ||
    aggregate_count   || "|" ||
    previous_hash

The first entry in a chain uses the genesis hash `"0".repeat(64)` as
`previous_hash`. Every subsequent entry uses the previous entry's
`current_hash`. A unique constraint on
`(election_cycle_id, office_id, sequence_number)` prevents two entries
from occupying the same chain position.

Any modification to any earlier row breaks the chain: the recomputed
hash of a later row will not match its stored `previous_hash`. The
`GET /tally/{officeId}/export` endpoint emits the full chain, which an
external verifier can walk using only the documented serialization
(no database, no AES key needed).

A hash chain makes unauthorized changes **detectable** under stated
assumptions. It does **not** prevent a privileged operator from
rewriting the entire chain. External checkpoints (signed exports,
published hashes in a public log) are needed for that. Documented as a
limitation.

**Idempotency via `processed_ballots`.**

Every vote.cast event carries a `ballot_token` (random UUID, unrelated
to voter identity). Before counting a vote, tally-service inserts the
ballot_token into `processed_ballots` (primary key). If the insert
succeeds, the vote is counted and the tally_entry is written. If the
insert fails with a `DataIntegrityViolationException`, the event is a
duplicate (Kafka redelivery) and is ignored. The whole operation is
transactional: either both `processed_ballots` and `tally_entry` are
written, or neither.

Tested under concurrency: 10 threads processing the same event
simultaneously → exactly one counts, nine are ignored.

**Decryption fail-closed.**

`VoteDecryptionServiceImpl` **refuses to start** if `TALLY_AES_KEY` is
unset. This is different from ballot-service's behavior, which generates
an ephemeral key if `BALLOT_AES_KEY` is unset. The asymmetry is deliberate:
if ballot-service's key changes (because it was ephemeral), all existing
votes become undecryptable, and the failure is obvious. If tally-service
were allowed to generate its own key, it would produce a key that does
not match the ballot key, and every vote would silently fail to decrypt.
Better to fail at startup with a clear message.

## Test counts

| Service | Tests |
|---|---|
| votingapp-common | 16 |
| identity-service | 24 |
| auth-service | 100 |
| election-service | 38 |
| candidate-service | 29 |
| voter-service | 45 |
| ballot-service | 34 |
| tally-service | 24 |
| **Total** | **310** |

Tally-service test breakdown:
- `TallyServiceApplicationTest` — 1 (context load)
- `HashChainServiceImplTest` — 8 (determinism, uniqueness, tampering detection)
- `TallyAggregationServiceImplTest` — 4 (duplicate rejection, first vote, subsequent vote, decryption failure)
- `TallyResultControllerTest` — 5 (auth, empty tally, one-vote tally, export, export auth)
- `DuplicateVoteCastTest` — 2 (second event ignored, distinct ballots count separately)
- `HashChainEndToEndTest` — 2 (chain validity, tampering detection)
- `TallyIdempotencyUnderConcurrencyTest` — 1 (10 threads, one counts)
- `EndToEndVotePipelineTest` — 1 (vote → Kafka → tally endpoint)

## Bugs found and fixed during Batch 7

**1. `electionId` vs `electionCycleId` in `VoteCastEvent`.**

Batch 1 declared the event with field `electionId`. By Batch 6, all
entities (Vote, VoterBallotStatus, TallyEntry) used `electionCycleId` to
match the `ElectionCycle` domain entity. The mismatch was invisible until
Batch 7.2, when tally-service's code called `event.electionCycleId()`
and the compiler reported "cannot find symbol". Fixed by renaming the
field in `VoteCastEvent` — the code in tally-service was already correct
against the new name.

Lesson: **shared contracts must be exercised by at least one real
producer AND one real consumer before they are called final.** The
`VoteCastEvent` was declared final in Batch 1; no consumer existed until
Batch 7.2. That is when its shape was actually validated. Six batches of
latency. Every other event in `votingapp-common` (`voter.verified`,
`candidate.approved`, etc.) has the same risk and will only be validated
when its consumer is finally built.

**2. Testcontainers Kafka class incompatibility.**

Two test classes tried to start a Kafka container:
- `ballot-service` `OutboxPublisherTest`
- `tally-service` `EndToEndVotePipelineTest`

Both initially used `org.testcontainers.containers.KafkaContainer` (the
deprecated class) with `confluentinc/cp-kafka:7.6.1`. This combination
times out waiting for a "KafkaServer started" log line that Confluent's
7.6.1 image (which defaults to KRaft) does not emit. The test failed in
the full reactor but sometimes passed in isolation due to timing.

Fixed by switching both to `org.testcontainers.kafka.KafkaContainer`
(the modern class) with `apache/kafka:3.8.0`. This is the image and
class pairing that Testcontainers 1.21.x actually supports for KRaft
mode.

Lesson: **Testcontainers has two `KafkaContainer` classes. Use the
right one for your image.** The deprecated `org.testcontainers.containers`
class only supports Confluent 7.4 and earlier. The modern
`org.testcontainers.kafka` class supports Apache Kafka and Confluent
7.4+. Always check the Testcontainers documentation for the current
recommendation.

**3. `WebClient` missing from tally-service test classpath.**

`EndToEndVotePipelineTest` used Spring's `WebClient` for HTTP polling,
but tally-service does not have `spring-boot-starter-webflux` in its
`pom.xml` (it does not call other services in production). Fixed by
using Java 17's built-in `java.net.http.HttpClient` instead.

Lesson: **test code is subject to the same classpath rules as production
code.** A dependency not in the service's POM is not available in the
service's tests, even if the same library is available in sibling services.

**4. Docker memory pressure in the full reactor.**

`ballot-service` tests use one Kafka container; `tally-service` tests use
another. When both run in the same `mvn test` invocation, Docker memory
(allocation depends on Docker Desktop settings) can be exhausted,
causing a container startup failure in the second service.

Mitigations:
- Increase Docker Desktop memory to at least 8 GiB.
- Do not run `mvn test` from two terminals in parallel.
- If `Container startup failed` appears, run `docker container prune -f`
  and re-run.

## Known limitations (Batch 7 scope)

- **Shared AES key** (D18=A). See the decision section above.
- **No external hash-chain checkpoints.** The export allows verification
  of the chain as recorded, but not detection of a full-chain rewrite by
  a privileged operator. The README documents this.
- **`computeCandidateCount` is O(chain length) per vote.** For each vote,
  the aggregation service scans the (election_cycle, office) chain to
  find the latest count for that candidate. This makes the total work
  quadratic in the number of votes. For a personal/educational project
  this is acceptable; a production system would keep a separate
  `candidate_latest` table updated per vote.
- **Dead-letter handling is not implemented.** If decryption fails
  repeatedly for the same event (e.g., due to key mismatch), the consumer
  will retry the same event indefinitely. A DLQ topic is needed to stop
  the retry loop and allow operator intervention. Documented for Batch 8
  or later.
- **No rate limiting or authentication on the tally endpoints beyond
  gateway-header trust.** Per-ADMIN scope enforcement is deferred to
  Batch 9.

## What Batch 8 covers

Three remaining services, all smaller than tally-service:
- **live-results-service** — consumes `tally.updated` events, provides
  WebSocket / SSE for aggregate updates, and a REST snapshot fallback.
- **notification-service** — sends emails, listens only on
  `notification.requested` (never on `vote.cast`).
- **audit-service** — append-only audit log, listens only on `audit.log`
  (never on `vote.cast` or `tally.updated`).
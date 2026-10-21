# Batch 6 Summary — Ballot Service

**Date:** October 2026
**Status:** Complete

## What was built

**ballot-service** (port 8087) — the most security-critical service in the
system. Owns vote casting, vote encryption, ballot generation, and the
transactional outbox pattern for reliable publication of `vote.cast`
events to Kafka.

Endpoints:
- `GET /ballot/me?electionCycleId=...` (VOTER only) — returns offices the
  caller is eligible for, filtered by registered jurisdiction, with a
  `hasVoted` flag per office. Candidates list is empty in Batch 6 (added
  in a future batch when CandidateServiceClient is built).
- `POST /votes` (VOTER only) — atomically casts a vote for one office,
  enforcing one-vote-per-office via database unique constraint. Returns
  a `ballotToken` (voter receipt) that is not linked to their identity.

**Infrastructure additions:**
- Apache Kafka 3.8.0 in KRaft mode (no Zookeeper) added to `docker-compose.yml`
- `postgres-init` updated with `ballot` and `tally` databases

**voter-service extension (Batch 6.5):**
- Added `senatorial_district` and `federal_constituency` to `voter_profile`
- Added `lga_mapping` lookup table seeded with Lagos and Kano
- Extended `VoterRegistrationService` to look up the mapping during
  registration; unmapped LGAs (all other states) get `null` districts and
  are ineligible for Senate and House of Representatives races
- Documented as D14=B — the full Nigerian electoral structure, with a
  representative seed to prove the mechanism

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
| **Total** | **286** |

## The security invariants proven by passing tests

1. **Vote unlinkability (D11).** `VoterUnlinkabilityTest` verifies:
    - `votes` has no `voter_id`, `user_id`, `app_identity_number`,
      `device_id`, `ip_address`, or `session_id` column
    - `voter_ballot_status` has no `ballot_token`, `vote_id`,
      `encrypted_choice`, or `candidate_id` column
    - No foreign key links the two tables
      If any of these is broken by a future migration, the build fails.

2. **Vote confidentiality.** `votes` has no plaintext `candidate_id` after
   the V2 migration (Batch 6.6). The vote choice is stored only as
   `encrypted_choice` (AES-256-GCM). A DB-only attacker sees ciphertext.
   This is documented as an at-rest encryption; it does not protect against
   an attacker who also holds the AES key (documented limitation).

3. **One-vote-per-office (D15).** `VoteCastingConcurrencyTest` fires 100
   concurrent inserts against `voter_ballot_status` and verifies:
    - Exactly 1 insert succeeds
    - Exactly 99 fail with `DataIntegrityViolationException`
    - No other errors
      The database unique constraint
      `(voter_id, election_cycle_id, office_id)` is the enforcement mechanism.

4. **Reliable publication (D9).** `OutboxPublisherTest` verifies:
    - An outbox row is written in the same transaction as the vote
    - `OutboxPublisher` publishes it to Kafka
    - The row is marked `sent_at` after broker acknowledgement
    - The message is discoverable on the `vote.cast` topic by a fresh consumer
      This prevents votes from being silently lost between DB commit and
      Kafka publish.

5. **AES-256-GCM properties.** `VoteEncryptionServiceTest` verifies:
    - Round-trip: encrypt then decrypt returns the original value
    - IV uniqueness: 100 encryptions of the same plaintext produce 100
      distinct ciphertexts (no IV reuse)
    - Tamper detection: a modified ciphertext fails decryption
    - Wrong-key rejection: decryption with a different key fails
    - Wrong-length key rejection: a 16-byte key is refused at startup

6. **Eligibility matrix.** `EligibilityCheckServiceTest` verifies all six
   office types (President, Governor, Senator, House of Reps, Chairman,
   Councillor) match the correct jurisdiction level and value, and that
   PENDING_VERIFICATION voters are never eligible.

## Key design decisions (all documented in README)

- **D9=A** — Kafka with transactional outbox pattern for reliable vote
  publication.
- **D10=A** — `VoterBallotStatus` lives in ballot-service, not voter-service.
  Atomic one-vote enforcement via database unique constraint.
- **D11=A** — No linking field between `votes` and `voter_ballot_status`.
  Vote-to-voter unlinkability at the schema level.
- **D12=A** — `processed_ballots` table in tally-service (Batch 7) keyed by
  `ballot_token` for idempotent event processing.
- **D13=A** — AES-256-GCM at rest, documented limitation (operator with key
  can decrypt).
- **D14=B** — Extend voter-service for senatorial districts and federal
  constituencies. Batch 6.5.
- **D15=A** — Unique constraint on `voter_ballot_status` for one-vote
  enforcement, plus optional `clientIdempotencyKey` in the request for
  client-side retry safety.
- **D16, D17** — Request/response shapes as designed.

## Known limitations (Batch 6 scope)

- **Ballot does not return candidates yet.** `GET /ballot/me` returns the
  eligible offices but with empty `candidates` lists. Batch 6.3's plan
  deferred candidate lookup to a future batch (needs a
  `CandidateServiceClient` and coordination with election-service's office
  and party endpoints). The vote-casting endpoint does accept a
  `candidateId` — the vote is cast against a specific candidate — but the
  ballot response does not display candidates to the voter yet. This means
  the end-to-end "vote for a candidate you saw on a ballot" flow is not
  fully functional until that batch is done.

- **`clientIdempotencyKey` is accepted but not enforced.** The request DTO
  accepts it, but the service does not use it to dedupe. The database
  unique constraint provides the actual one-vote guarantee. A duplicate
  request from the same client with the same key returns the same error
  as any duplicate request ("already voted"). Client-side idempotency for
  network retries is Batch 7+ work.

- **The outbox publisher uses `fixedDelayString` with a property named
  `poll-interval-ms`** — the yml was changed from `poll-interval: PT1S` to
  `poll-interval-ms: 1000` to make `@Scheduled` work. This is a small
  inconsistency that other services do not have.

- **No service-to-service authentication for ballot-service calls to
  voter-service and election-service.** The `X-User-Id` header is set to
  a placeholder in `ElectionServiceClientImpl`. Batch 9 with mTLS or
  service tokens will fix this.

- **The AES key is ephemeral if `BALLOT_AES_KEY` is unset.** All votes
  become undecryptable on restart. A loud WARN is logged. For a real
  election, this key must be set to a persistent value and stored in a
  secrets manager.

## Bugs found and fixed during Batch 6

- **JsonSerializer vs StringSerializer.** Kafka producer was configured
  with `JsonSerializer`, which double-serialized the already-JSON string
  payload. Fixed to `StringSerializer`.
- **Kafka Testcontainers memory pressure.** Multiple test classes each
  starting a Kafka container exhausted Docker memory. Fixed by removing
  Kafka from all tests except `OutboxPublisherTest`.
- **Missing `JavaTimeModule` in test `ObjectMapper`.** `VoteCastEvent`
  contains `Instant` fields; without the JSR-310 module, Jackson serialization
  fails. Fixed in `VoteCastingServiceTest`.
- **Local PostgreSQL on port 5432.** A native Windows PostgreSQL 18 service
  was intercepting connections from the host to `localhost:5432`, so Flyway
  was hitting the wrong database. Fixed by stopping the local service
  (`net stop postgresql-x64-18` as Administrator). This is documented in
  the README.
- **Plaintext `candidate_id` in `votes`.** The vote choice was stored in
  plaintext alongside the encrypted version, making encryption decorative.
  Fixed by V2 migration (Batch 6.6) dropping the column.
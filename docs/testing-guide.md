# Testing Guide

**Last updated:** Batch 11.2

How to run the test suite, what it covers, what it doesn't, and what to check before trusting a "green" build.

## Test categories

| Category | Framework | Runs in | Speed |
|---|---|---|---|
| Unit tests | JUnit 5 + Mockito | JVM only | Fast (~seconds) |
| Integration tests | Spring Boot Test + Testcontainers | Real Postgres + Kafka in Docker | Slow (~minutes per module) |
| Concurrency tests | JUnit + multithreading | Testcontainers | Slow |
| Contract tests | `TopicSubscriptionTest`, `VoteCastEventTest`, `VoterUnlinkabilityTest` | JVM only (reflection + classpath scanning) | Fast |

There is no separate `*IT` test phase. Integration tests are named `*Test` like unit tests and run in the same `mvn test` phase.

## Prerequisites

- **Docker Desktop running** with **≥ 8 GiB memory** allocated (Settings → Resources → Memory).
- **JDK 17** — verified by `mvn -version`.
- **Maven 3.9+**.
- **Ports 5432, 9092 free** — Testcontainers spins up Postgres and Kafka on random ports, but if the ports are already in use by other processes, tests may fail to start containers.

**Do not run `mvn test` from two terminals in parallel.** Testcontainers will exceed Docker's memory limit and containers will fail to start.

## Running the full suite

From `backend/`:

```cmd
mvn test
```

**Expected duration:** 20–40 minutes on a modern machine with 8 GiB Docker memory. The bottleneck is Testcontainers startup per module.

**Expected output:** All tests pass, final summary shows 329 tests (as of Batch 8.4).

If a test fails with `Container startup failed`:

1. Check for leftover containers:

   ```cmd
   docker ps -a | findstr testcontainers
   ```

2. Clean up stopped containers:

   ```cmd
   docker container prune -f
   ```

3. Retry the failing module alone:

   ```cmd
   mvn -pl <module> test
   ```

## Running a single module

This is the recommended workflow during development — the full suite is too slow to run on every change.

```cmd
mvn -pl auth-service test
```

## Running a single test class

```cmd
mvn -pl auth-service -Dtest=AuthControllerTest test
```

## Running a single test method

```cmd
mvn -pl auth-service -Dtest=AuthControllerTest#shouldLoginSuccessfully test
```

## Test counts by module

Expected at the end of Batch 8.4:

| Module | Tests | Category |
|---|---:|---|
| `votingapp-common` | 16 | Unit + contract |
| `identity-service` | 24 | Unit + integration |
| `auth-service` | 100 | Unit + integration |
| `election-service` | 38 | Unit + integration |
| `candidate-service` | 29 | Unit + integration |
| `voter-service` | 45 | Unit + integration |
| `ballot-service` | 34 | Unit + integration |
| `tally-service` | 28 | Unit + integration |
| `live-results-service` | 4 | Unit |
| `notification-service` | 5 | Unit |
| `audit-service` | 6 | Unit |
| **Total** | **329** | |

If a module's test count is lower than the number above, something was disabled or removed. Investigate before accepting the build.

## The security-invariant tests

These are the most important tests in the suite. They enforce guarantees that cannot be broken by a future change without a build failure.

### `VoteCastEventTest` (`votingapp-common`)

**What it verifies:** The `VoteCastEvent` class does not contain fields named `voterId`, `deviceId`, `appIdentityNumber`, `userId`, `ipAddress`, or `voterEmail`.

**Why it matters:** If a future refactor adds a voter identity field to the Kafka payload, this test fails. The `vote.cast` event would then leak voter identity to any Kafka reader — compromising vote secrecy for the entire system.

**How it works:** Reflection over the event class's fields. No runtime, no containers. Fast and reliable.

### `VoterUnlinkabilityTest` (`ballot-service`)

**What it verifies:**

- The `votes` table has no `voter_id`, `user_id`, `app_identity_number`, `device_id`, `ip_address`, `session_id`, or `candidate_id` column.
- The `voter_ballot_status` table has no `ballot_token`, `vote_id`, `encrypted_choice`, or `candidate_id` column.
- No foreign key links the two tables.

**Why it matters:** This is the schema-level guarantee that a database breach cannot link a vote to a voter. If broken, the entire D5/D11 design fails.

**How it works:** JDBC metadata query against the migrated schema. Requires a real Postgres container via Testcontainers.

### `TopicSubscriptionTest` (`notification-service`, `audit-service`)

**What it verifies:** No `@KafkaListener` in the module subscribes to `vote.cast` or `tally.updated`.

**Why it matters:** If `notification-service` accidentally starts consuming `vote.cast`, it could send "you voted" emails — deanonymizing votes. If `audit-service` consumes `vote.cast`, it could log individual vote payloads — the same risk.

**How it works:** Classpath scanning for `@KafkaListener` annotations, extracting the `topics` attribute, and failing the test if a forbidden topic is found.

### `TallyIdempotencyUnderConcurrencyTest` (`tally-service`)

**What it verifies:** Ten threads processing the same `vote.cast` event simultaneously result in exactly one tally increment.

**Why it matters:** Kafka delivers at-least-once. Without idempotency, duplicate deliveries inflate vote counts.

**How it works:** Real Postgres container. Ten threads call `TallyAggregationService.processVoteCast(event)`. The test asserts that `processed_ballots` has one row and the tally count increased by exactly one.

### `VoteCastingConcurrencyTest` (`ballot-service`)

**What it verifies:** One hundred concurrent inserts for the same voter and office result in exactly one success and 99 constraint violations.

**Why it matters:** This is the atomic one-vote-per-office guarantee. If broken, a race condition allows double votes.

**How it works:** Real Postgres container. One hundred threads call the `voter_ballot_status` insert. The test asserts exactly one row was inserted.

### `HashChainServiceImplTest` (`tally-service`)

**What it verifies:**

- Hash computation is deterministic.
- Different inputs produce different hashes.
- Modifying an earlier entry breaks the chain — the verifier fails.
- Chain verification walks from the genesis entry forward.

**Why it matters:** This is the tamper-evidence mechanism. If broken, a modified tally would appear legitimate.

**How it works:** Unit tests over `HashChainServiceImpl` — no containers.

### `HashChainEndToEndTest` (`tally-service`)

**What it verifies:** Real `tally_entry` rows in a real database form a valid chain after several votes. Modifying one row via SQL is detected by the verifier.

**Why it matters:** Confirms the chain works against the actual schema, not just the hash function.

**How it works:** Testcontainers Postgres. Inserts rows via the service, calls the verifier, modifies a row via `UPDATE`, calls the verifier again, and asserts failure.

### `OutboxPublisherTest` (`ballot-service`)

**What it verifies:** A `vote.cast` event is reliably published to Kafka even if Kafka was down when the vote was cast.

**Why it matters:** Without the outbox, a vote could be committed to the database but lost if Kafka publishing fails.

**How it works:** Testcontainers Kafka. Writes a vote, creating an outbox row. Kafka is initially unreachable. After Kafka comes up, the publisher thread polls and publishes. The test asserts the message appears on the topic.

## What the tests do NOT cover

### No end-to-end browser/API tests

There are no Playwright, Selenium, or full-stack API tests. The gateway is tested in isolation via `RateLimitFilterTest`, and each service is tested with MockMvc, but there is no test that exercises the complete flow:

`browser → gateway → service → database → response`

**Implication:** A change to the gateway's routing configuration could break a real request flow without any test failing. This is a gap — see "What to add next".

### No load or performance tests

There is no JMeter, Gatling, or k6 load test. The system has never been tested with more than approximately 100 concurrent requests; the concurrency tests fire 100 threads at one operation.

**Implication:** Behaviour under real traffic is unknown.

### No chaos or failure-injection tests

There are no tests that deliberately kill a service, drop network packets, or simulate Kafka outages. The `OutboxPublisherTest` simulates Kafka being down at startup, but no other failure is tested.

**Implication:** Recovery behaviour under partial failures is unverified.

### No cross-service integration test

Each service's tests use Testcontainers for its own database and Kafka, but no test spins up all 11 services and sends a request through the full flow.

**Implication:** A bug in a REST client, such as `ElectionServiceClient` in `ballot-service`, would only be caught by that client's specific test, not by an integration test.

### No contract tests between services

There's no Pact or Spring Cloud Contract test. If `election-service` changes its `/offices` response schema, `ballot-service`'s client will fail at runtime — no test catches it.

**Implication:** Schema changes require manual verification.

### No accessibility tests on the future React Native client

No client exists yet, so no tests.

## How to know if a "green" build is trustworthy

A green build means:

- Every documented security invariant is enforced.
- Every service's business logic is tested in isolation.
- Every cross-service call is tested with MockWebServer or a mock client.
- Every Kafka producer/consumer is tested with a real broker for critical paths.

A green build does **not** mean:

- The full system works end-to-end.
- The system is production-ready.
- The system handles failures gracefully.
- Load behaviour is acceptable.

Before claiming "the system works," do a manual end-to-end test:

1. Start the full Docker stack.
2. Log in as Super Admin.
3. Create an election cycle, an office, a party, a candidate, and approve the candidate.
4. Register an identity, register a voter, and approve the voter.
5. Log in as the voter, get the ballot, and cast a vote.
6. Query the tally and confirm it shows one vote.
7. Open the live-results WebSocket and confirm the aggregate update arrives.

If steps 1–7 succeed, the system works for the happy path. If any step fails, the tests didn't catch it.

See `docs/api-reference.md` (planned) for the exact commands for the manual walkthrough.

## Known flaky tests

### `TallyIdempotencyUnderConcurrencyTest`

**Symptom:** Occasionally fails with `expected 1 but was 2`.

**Cause:** A pre-existing bug in the `processed_ballots` insert logic — `saveAndFlush` was being used instead of a native `INSERT ... ON CONFLICT DO NOTHING`. Fixed in Batch 8.3.

**If it recurs:** Check that `ProcessedBallotRepository.insertIgnoreConflict()` is still using the native query, not `saveAndFlush`.

### `OutboxPublisherTest`

**Symptom:** Kafka container takes more than 60 seconds to become ready on slow machines.

**Cause:** Kafka's default `start_period` is generous, but under heavy load the broker can take longer.

**Mitigation:** The test should already have a `start_period` of 60 seconds on the container. If it still fails, increase Docker memory or retry.

### Any test that starts a Kafka container

**Symptom:** `Container startup failed` on machines with less than 8 GiB Docker memory.

**Cause:** Testcontainers starts a real Kafka broker (JVM + broker). Each Kafka container uses approximately 1 GiB.

**Mitigation:** Increase Docker memory, or run one Kafka-dependent test class at a time.

## What to add next

Prioritized list of test improvements:

1. **End-to-end API test** — a script or test that runs the full happy-path flow against the Docker stack. Could be a Bash script or a JUnit test using RestAssured. Would catch gateway routing bugs.
2. **Contract tests** — Spring Cloud Contract between service clients and servers. Would catch schema drift.
3. **Failure injection** — a test that kills Kafka mid-vote and verifies the outbox recovers.
4. **Load test** — Gatling or k6 test against a running stack, targeting vote casting (the highest-traffic operation).
5. **Chaos test** — a test that kills `tally-service` mid-election and verifies votes queue in Kafka and are processed on restart.
6. **Automated metadata sanitization test** — scans every `AuditActionType` and fails if any metadata value matches a sensitive pattern (password, OTP, ciphertext).
7. **`votedCount` assertion in `/voters/stats`** — currently always 0; a test should assert this is documented behaviour, not a silent bug.

None of these is implemented. They are documented for future work.

## How to test a service in isolation

For a service that has a datasource (all except gateway and live-results):

```bash
mvn -pl auth-service test
```

The Testcontainers configuration spins up Postgres (and Kafka, if the service uses it). Migrations run automatically via Flyway. Each test class gets a fresh database.

For gateway (no datasource, no Kafka):

```bash
mvn -pl api-gateway test
```

Pure unit tests — fast.

For live-results (no datasource, but uses Kafka):

```bash
mvn -pl live-results-service test
```

Kafka container is spun up only for tests that need it.

## Test configuration tips

### Increasing Testcontainers startup timeout

If a test times out waiting for a container to start, add this to the test class:

```java
@Testcontainers
class MyIntegrationTest {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
        .withStartupTimeout(Duration.ofMinutes(3));
}
```

### Reusing containers across test classes

Testcontainers supports reuse via `.withReuse(true)` plus the `~/.testcontainers.properties` file:

```properties
testcontainers.reuse.enable=true
```

This speeds up consecutive test runs but can leave containers running. Clean up periodically:

```cmd
docker container prune -f
```

### Skipping Kafka for non-Kafka tests

If a test doesn't touch Kafka, don't start a Kafka container for it. Use `@SpringBootTest` without the Kafka dependency, or the container-free `@MockBean KafkaTemplate`.

The full reactor runs faster this way — the original design (from the batch summaries) puts Kafka only in tests that need it, which is why the total time is 20–40 minutes and not 2 hours.

## What to report when a test fails

Before asking for help, gather:

1. **The test class name** — e.g., `TallyIdempotencyUnderConcurrencyTest`.
2. **The failing assertion** — the exact message. Example: `expected: <1> but was: <2>`.
3. **The module** — `tally-service`.
4. **Whether it fails consistently or intermittently** — run it three times.
5. **Docker state** — run `docker ps -a | findstr testcontainers`.
6. **The full stack trace** from Surefire: `target/surefire-reports/<test-class>.txt`.

Without the stack trace and the test class name, diagnosis is guesswork.

## Summary

| Task | Command |
|---|---|
| Run everything | `mvn test` (from `backend/`, ~20–40 min) |
| Run one module | `mvn -pl <module> test` |
| Run one class | `mvn -pl <module> -Dtest=<ClassName> test` |
| Run one method | `mvn -pl <module> -Dtest=<ClassName>#<method> test` |
| Clean up Testcontainers | `docker container prune -f` |
| Check Docker memory | `docker info --format '{{.MemTotal}}'` |

The test suite is the primary defence against regressions. It is worth the 20–40 minute runtime to know that a change didn't break a security invariant. Do not skip it before a merge.
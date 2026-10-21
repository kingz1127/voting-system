# Nigerian Political Voting System

A personal, educational microservices voting platform that models Nigerian
election structures: Presidential, Governor, Senate, House of Representatives,
Chairman, and Councillor.

## Status — read this first

- This is **NOT** an official Nigerian election system.
- This is **NOT** affiliated with INEC.
- This is **NOT** connected to NIMC.
- This is **NOT** suitable for legally binding public elections.
- The "App Identity Number" issued by this system is **not** a Nigerian
  National Identification Number. It is issued entirely within this
  application and has no legal standing.

This project is a personal/portfolio/learning exercise. Any real use should
be limited to simulations, non-official association elections (student
unions, cooperatives, clubs), and educational demonstrations.

## Repository layout

    nigerian-voting-system/
    ├── backend/                       Spring Boot microservices (Java 17)
    │   ├── pom.xml                    Parent POM (aggregator)
    │   ├── votingapp-common/          Shared enums, DTOs, events, constants
    │   ├── identity-service/          App Identity Number issuance, verify
    │   ├── auth-service/              Login, JWT, OTP, sessions, recovery
    │   ├── election-service/          Election cycles, offices, parties
    │   ├── candidate-service/         Candidate registration and approval
    │   ├── voter-service/             Voter profiles, verification, turnout
    │   └── ballot-service/            Ballot generation and vote casting
    ├── infrastructure/                Local Docker infrastructure
    │   ├── docker-compose.yml         Postgres, Redis, Kafka
    │   └── postgres-init/             One-time DB provisioning SQL
    ├── docs/                          Design, security, operational docs
    │   ├── batch4-summary.md
    │   ├── batch5-summary.md
    │   └── batch6-summary.md
    ├── .env.example                   Environment variable template
    ├── .gitignore
    └── README.md

The React Native client (`voting-app/`) is added in a later phase.
The API Gateway, Tally, Live Results, Notification, and Audit services
are added in later batches.

## Backend module status

| Module | Purpose | Status | Tests |
|---|---|---|---|
| `votingapp-common` | Shared enums, DTOs, events, constants | Complete (Batch 1) | 16 |
| `identity-service` | App Identity Number issuance, internal verify | Complete (Batch 5.3a) | 24 |
| `auth-service` | Login, JWT, OTP, session, recovery, admin assignments | Complete (Batch 4.7) | 100 |
| `election-service` | Election cycles, offices, parties | Complete (Batch 4.3) | 38 |
| `candidate-service` | Candidate registration and approval | Complete (Batch 4.6) | 29 |
| `voter-service` | Voter profiles, verification, turnout, districts | Complete (Batch 6.5) | 45 |
| `ballot-service` | Ballot generation and vote casting | Complete (Batch 6.6) | 34 |
| `tally-service` | Hash-chained tally aggregation | Not started | — |
| `live-results-service` | Real-time aggregate results | Not started | — |
| `notification-service` | Email and SMS dispatch | Not started | — |
| `audit-service` | Append-only audit log | Not started | — |
| `api-gateway` | Single entry point and routing | Not started | — |

Test count breakdowns:

- `identity-service`: 18 unit + 6 verify-service unit = 24.
- `auth-service`: 73 unit + 27 Testcontainers + MockMvc integration = 100.
- `election-service`: 17 unit + 21 MockMvc integration = 38.
- `candidate-service`: 10 unit + 11 MockMvc integration + 8 MockWebServer client = 29.
- `voter-service`: 13 unit + 8 MockWebServer client + 24 MockMvc integration = 45.
- `ballot-service`: 6 encryption + 8 eligibility + 7 vote-casting unit
  + 1 concurrency + 4 unlinkability + 2 outbox + 5 controller + 1 context
    = 34.

Total across the reactor as of Batch 6.6: **286 tests, all passing.**

## Prerequisites

- **JDK 17** — required by the parent POM's `<release>` element. Verify with
  `java -version`.
- **Maven 3.9+** — verify with `mvn -version`.
- **Docker Desktop** — required for local PostgreSQL, Redis, Kafka, and for
  the Testcontainers integration tests. Docker Desktop must be running
  before you start any service or run `mvn test`.

### Windows note

If your shell's default `java` is a different JDK from the one Maven uses,
you will see confusing errors. Verify both:

    java -version
    mvn -version

The version reported by `mvn -version` (not by `java -version`) is the one
Maven compiles with. Both should be 17.x for this project.

### Testcontainers and Docker Desktop

Testcontainers 1.21.4 or newer is required for compatibility with Docker
Desktop 25+. The parent POM pins `testcontainers.version` accordingly.

### Docker memory

The `auth-service`, `election-service`, `candidate-service`,
`voter-service`, and `ballot-service` integration tests start Postgres
containers (and Redis for auth-service, Kafka for ballot-service). Docker
Desktop default memory (3.77 GiB on a fresh install) can be tight.

If integration tests fail with `Container startup failed` or the JVM dies
during the run, increase Docker Desktop's memory allocation to at least
**8 GiB** via **Settings → Resources → Advanced → Memory**.

**Do not run `mvn test` in two terminals at once.** Each invocation starts
multiple Postgres (and Kafka) containers. Two parallel runs exhaust
Docker's memory and slow each other down dramatically.

### Port 5432 conflict with local PostgreSQL

If a local PostgreSQL installation is running on this machine and
listening on port 5432, it will conflict with the Docker Postgres
container. Connections from the host to `localhost:5432` may route to
the wrong server. Stop the local service before starting the Docker
infrastructure:

    # On Windows (as Administrator)
    net stop postgresql-x64-18

    # Or via Services GUI: services.msc

This is the same issue that broke Flyway in Batch 6.6. Verify with:

    netstat -ano | findstr :5432

There should be **one** LISTENING entry (the Docker container) after the
local service is stopped.

## Building and testing

From `backend/`:

    mvn -q -DskipTests clean install
    mvn test

Expected at the end of Batch 6.6 (with Docker running):

    votingapp-common    Tests run: 16,  Failures: 0, Errors: 0, Skipped: 0
    identity-service    Tests run: 24,  Failures: 0, Errors: 0, Skipped: 0
    auth-service        Tests run: 100, Failures: 0, Errors: 0, Skipped: 0
    election-service    Tests run: 38,  Failures: 0, Errors: 0, Skipped: 0
    candidate-service   Tests run: 29,  Failures: 0, Errors: 0, Skipped: 0
    voter-service       Tests run: 45,  Failures: 0, Errors: 0, Skipped: 0
    ballot-service      Tests run: 34,  Failures: 0, Errors: 0, Skipped: 0
    Total               286 tests, all passing

Tests marked with Testcontainers will fail if Docker is not running.

## Local infrastructure

PostgreSQL, Redis, and Kafka run in Docker containers defined in
`infrastructure/docker-compose.yml`.

### Start infrastructure

    cd infrastructure
    docker compose up -d
    docker compose ps

Expected output from `docker compose ps`:

    NAME              IMAGE                   STATUS
    voting-postgres   postgres:16.3-alpine    Up ... (healthy)
    voting-redis      redis:7.2-alpine        Up ... (healthy)
    voting-kafka      apache/kafka:3.8.0      Up ... (healthy)

The first time the Postgres container is created,
`postgres-init/01-create-databases.sql` runs and provisions per-service
databases (`identity`, `auth`, `election`, `candidate`, `voter`, `ballot`,
`tally`). To reset everything:

    docker compose down -v
    docker compose up -d

`down -v` deletes the data volumes and re-runs the init script.

### Apply migrations to the local databases

Flyway runs automatically when a service starts. To apply migrations
without starting a service (useful for inspecting schema), run:

    cd backend
    mvn -pl <service-name> flyway:migrate \
      -Dflyway.url=jdbc:postgresql://localhost:5432/<db> \
      -Dflyway.user=voting \
      -Dflyway.password=voting

For example, to migrate `ballot`:

    mvn -pl ballot-service flyway:migrate \
      -Dflyway.url=jdbc:postgresql://localhost:5432/ballot \
      -Dflyway.user=voting \
      -Dflyway.password=voting

### Stop infrastructure

    docker compose down         # keeps data
    docker compose down -v      # deletes data

### Connect to a database

    docker exec -it voting-postgres psql -U voting -d identity
    docker exec -it voting-postgres psql -U voting -d auth
    docker exec -it voting-postgres psql -U voting -d election
    docker exec -it voting-postgres psql -U voting -d candidate
    docker exec -it voting-postgres psql -U voting -d voter
    docker exec -it voting-postgres psql -U voting -d ballot
    docker exec -it voting-postgres psql -U voting -d tally

### Connect to Redis

    docker exec -it voting-redis redis-cli

### Connect to Kafka

    docker exec -it voting-kafka /opt/kafka/bin/kafka-topics.sh \
      --bootstrap-server localhost:9092 --list

The Postgres container creates a single superuser named `voting` with
password `voting`. That user owns all service databases. Batch 10 will
replace this with per-service users and least-privilege grants for
production deployments; for local development, a single user is fine.

### Note on PostgreSQL version

The container image is `postgres:16.3-alpine`. Flyway 10.17.3 officially
supports up to PostgreSQL 16. If your Docker instance reports a newer
PostgreSQL version (e.g. 18.x), Flyway will log a warning but still
migrate. Investigate before deploying beyond local development.

### Note on Kafka version

The container image is `apache/kafka:3.8.0`, running in KRaft mode (no
Zookeeper). Testcontainers uses `confluentinc/cp-kafka:7.6.1` internally
because the `KafkaContainer` class is only compatible with Confluent's
image. Both are Kafka; the choice is which works with the tool.

## Running services locally

Each service has a `dev` profile that enables Swagger UI and DEBUG logging.

### Start all local infrastructure first

    cd infrastructure
    docker compose up -d

### Start a service

From `backend/`:

    mvn -pl <service-name> spring-boot:run -Dspring-boot.run.profiles=dev

Or in IntelliJ: open the `*ServiceApplication.java`, set **Active profiles**
to `dev`, run.

### Ports

| Service | Port | Health | Swagger (dev) |
|---|---|---|---|
| identity-service | 8082 | `/actuator/health` | `/swagger-ui/index.html` |
| auth-service | 8083 | `/actuator/health` | `/swagger-ui/index.html` |
| election-service | 8084 | `/actuator/health` | `/swagger-ui/index.html` |
| candidate-service | 8085 | `/actuator/health` | `/swagger-ui/index.html` |
| voter-service | 8086 | `/actuator/health` | `/swagger-ui/index.html` |
| ballot-service | 8087 | `/actuator/health` | `/swagger-ui/index.html` |

### Identity-service (port 8082)

Endpoints:
- `POST /identity/register` (public) — issue an App Identity Number
- `POST /identity/verify` (internal, requires `X-Service-Token` header)
  — cross-check an AIN against a name/selfie

`/identity/verify` is called by voter-service during voter registration.
It must **not** be exposed through the public API Gateway when Batch 9
arrives. It requires `IDENTITY_SERVICE_TOKEN` to be set (shared secret
with voter-service); if the token is unconfigured, it returns 403.

### Auth-service (port 8083)

Endpoints:
- `POST /auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/otp/verify`
- `POST /auth/recovery/start`, `/confirm-otp`, `/confirm-biometric`, `/complete`
- `POST /admin/assignments`, `GET /admin/assignments/{adminId}`,
  `DELETE /admin/assignments/{id}`
- `GET /admin/assignments/{adminId}/has-scope` (internal, SUPER_ADMIN only)

`DevDataSeeder` creates `superadmin` / `admin` on first startup under the
`dev` profile. **Never** create this account in production.

### Election-service (port 8084)

Endpoints:
- `POST /elections`, `GET /elections`, `GET /elections/{id}`,
  `POST /elections/{id}/force-close`
- `POST /offices`, `GET /offices?electionCycleId=...` or
  `?jurisdictionLevel=...&jurisdictionValue=...`
- `POST /parties`, `GET /parties`

`ElectionCloseJob` runs every 60 seconds.

**Jurisdiction value format:** `office.jurisdictionValue` must use the
slash-separated path format:
- `NATIONAL` → `"NG"`
- `STATE` → `"NG/LAGOS"`
- `SENATORIAL_DISTRICT` → `"Lagos West"` (name, not path)
- `FEDERAL_CONSTITUENCY` → `"Ikeja"` (name, not path)
- `LGA` → `"NG/LAGOS/Ikeja"`
- `WARD` → `"NG/LAGOS/Ikeja/Ward 5"`

Senatorial district and federal constituency use their names because they
do not have a canonical path format. The eligibility check in
ballot-service matches against `voter_profile.senatorial_district` and
`voter_profile.federal_constituency`, which come from the LGA mapping in
voter-service.

### Candidate-service (port 8085)

Endpoints:
- `POST /candidates` (ADMIN, scope verified via auth-service)
- `GET /candidates?officeId=...`
- `POST /candidates/{id}/approve` (SUPER_ADMIN)
- `POST /candidates/{id}/reject` (SUPER_ADMIN, reason required)

### Voter-service (port 8086)

Endpoints:
- `GET /voters/me` (VOTER only)
- `GET /voters/pending-review` (ADMIN or SUPER_ADMIN)
- `POST /voters/{id}/decision` (ADMIN or SUPER_ADMIN, reason required for REJECT)
- `GET /voters/stats?state=&lga=` (any authenticated)

Requires identity-service running and reachable at `IDENTITY_SERVICE_URL`,
plus the shared `IDENTITY_SERVICE_TOKEN` configured on both sides.

### Ballot-service (port 8087)

Endpoints:
- `GET /ballot/me?electionCycleId=...` (VOTER only)
- `POST /votes` (VOTER only)

Requires voter-service and election-service running. Both are called
during ballot generation and vote casting.

**Security design:** the `votes` table has no plaintext `candidate_id`
column. The vote choice is stored only as `encrypted_choice`
(AES-256-GCM). A DB administrator without the AES key cannot determine
which candidate was voted for. This is documented at-rest encryption,
not end-to-end encryption; an attacker who also holds the AES key can
decrypt.

**Ballot token:** `POST /votes` returns a `ballotToken` (UUID). It is the
voter's receipt. It is not linked to their identity in any way. Keep it
if you want a record of having voted; it cannot be used to retrieve which
candidate you voted for.

**Outbox pattern:** the vote and the outbox row are written in a single
transaction. A scheduled publisher sends outbox rows to Kafka's
`vote.cast` topic and marks them sent. If the process crashes between
the DB commit and the Kafka publish, the outbox row persists and is
retried on restart. This is the pattern that prevents votes from being
silently lost.

### Authentication model for downstream services

**Only `auth-service` validates JWTs.** All other services
(`election-service`, `candidate-service`, `voter-service`, `ballot-service`)
trust two HTTP headers that the API Gateway (Batch 9) will set:

- `X-User-Id` — UUID of the authenticated user
- `X-User-Role` — `SUPER_ADMIN`, `ADMIN`, or `VOTER`

In development, any client can forge these headers. Downstream services
must not be exposed to the public internet before Batch 9 deploys the
gateway with header-stripping.

To call a downstream endpoint manually in development:

    curl -X POST http://localhost:8084/elections \
      -H "Content-Type: application/json" \
      -H "X-User-Id: 00000000-0000-0000-0000-000000000001" \
      -H "X-User-Role: SUPER_ADMIN" \
      -d '{"year":2027,"startDateTime":"2027-06-01T00:00:00Z","endDateTime":"2027-06-15T00:00:00Z"}'

## Development conventions

- **Every `.java` file must start with a `package` declaration.**
- **Enums** live in `votingapp-common` if shared, or in the service's own
  `enums/` if service-local.
- **Entities** never cross module boundaries.
- **DTO suffixes** — request DTOs end in `Request`, response DTOs end in
  `Response`.
- **REST paths** — plural nouns, kebab-case for multi-word segments.
- **Kafka topics** — lowercase, dot-separated, `<domain>.<event>`.
- **Service interfaces** in `service/`. Implementations in `service/impl/`
  with an `Impl` suffix.
- **Flyway owns the schema.** Hibernate runs with `ddl-auto: validate`.
- **Swagger** is enabled only in the `dev` profile.
- **Secrets** — never commit real secrets. Environment variables locally,
  Kubernetes Secrets in deployment.
- **The parent POM's compiler plugin must not declare
  `<annotationProcessorPaths>`.**
- **Test files must end in `Test`, not `IT`.**
- **Testcontainers for integration tests.** Each test class starts its own
  container(s). Do not run `mvn test` in parallel from two terminals.
- **Use `MockMvc` for HTTP-layer tests, not `TestRestTemplate`.**
- **Use `MockWebServer` for testing `WebClient` / `RestTemplate` clients.**
- **Every service that injects `SecureRandom` or `Clock` must declare the
  corresponding `@Bean`.**
- **`@ConfigurationPropertiesScan` is required** on the application class
  for any `@ConfigurationProperties` record to bind.
- **`@ExceptionHandler` must be unique per exception type across
  `@ControllerAdvice` classes.**
- **Every `GlobalExceptionHandler` with `@ExceptionHandler(Exception.class)`
  must also have an explicit `@ExceptionHandler(ResponseStatusException.class)`.**
- **Lazy JPA associations accessed outside a transaction throw
  `LazyInitializationException`.** Use `JOIN FETCH` when mapping to DTOs
  outside the `@Transactional` scope.
- **Cross-service references use UUIDs, not foreign keys.**
- **Downstream services trust `X-User-*` headers set by the gateway.**
- **Cross-service clients fail closed.**
- **Kafka producer serializer must be `StringSerializer`**, not
  `JsonSerializer`, when the payload is already JSON-serialized by the
  application (as in ballot-service's `VoteCastingServiceImpl`). Using
  `JsonSerializer` double-serializes the payload and breaks consumers.
- **Only test classes that actually need Kafka should start a Kafka
  container.** Kafka Testcontainers containers consume ~1 GB each and
  exhaust Docker memory quickly if every test class starts one. In
  ballot-service, only `OutboxPublisherTest` needs a live Kafka; the rest
  use `spring.kafka.bootstrap-servers=localhost:9092` with a
  `poll-interval-ms=999999999` to disable scheduling.
- **When a `@Scheduled` method is present, disable it in tests** that
  write the same rows it might process, or the test will race the
  scheduler. Use a very high `poll-interval-ms` in
  `@SpringBootTest(properties = {...})`.
- **The `votes` table must never have a plaintext `candidate_id` column.**
  Vote choice is stored only as `encrypted_choice`. The unlinkability
  test enforces this.

## Security posture

- Access tokens are short-lived (default 15 minutes); refresh tokens rotate.
- JWT signing uses HS256. Migration to RS256 comes in Batch 9.
- Refresh tokens are **hashed** in Redis (SHA-256).
- OTPs are **hashed** in Redis (SHA-256), 5-minute TTL, 5-attempt limit.
- Passwords are BCrypt cost factor 12.
- One active session per user.
- Biometric authentication is challenge-response, hardware-backed. **Not yet
  implemented.**
- `vote.cast` events carry an opaque `ballotToken`, never a `voterId`
  (enforced by test in `votingapp-common`).
- Notification and Audit services will not subscribe to `vote.cast` or
  `tally.updated` (enforced by future architecture test).
- Aggregated results are public; individual ballots are never exposed.
- `/identity/verify` requires `X-Service-Token` matching
  `IDENTITY_SERVICE_TOKEN`.
- **Downstream services do not validate JWTs.** They trust `X-User-Id` /
  `X-User-Role` headers, set by the gateway.
- **`candidate-service` verifies admin scope via auth-service.**
  **`voter-service` verifies AIN via identity-service.** Both fail closed.
- **Facial verification is not implemented.**
- **Vote unlinkability is enforced at the schema level.** `votes` has no
  identity field; `voter_ballot_status` has no vote field; no FK joins them.
  A test verifies this.
- **Vote choice is encrypted at rest (AES-256-GCM).** `votes` has no
  plaintext `candidate_id`. Only `encrypted_choice` exists. An operator
  with the AES key can decrypt; without it, they cannot. This is
  documented at-rest encryption, not end-to-end.
- **One-vote-per-office is enforced by a database unique constraint**
  on `(voter_id, election_cycle_id, office_id)`. A concurrency test
  verifies it holds under 100 parallel inserts.
- **Votes are not silently lost between DB commit and Kafka publish.**
  The transactional outbox pattern guarantees publication. A test
  verifies the publisher works.

Full threat model: `docs/security-threat-model.md` (added in Batch 11).

## Documentation

Design and security documentation lives in `docs/`:

- `docs/requirements-traceability.md` (planned)
- `docs/architecture-overview.md` (planned)
- `docs/architecture-decisions.md` (planned)
- `docs/security-threat-model.md` (planned)
- `docs/voting-integrity-limitations.md` (planned)
- `docs/batch4-summary.md`
- `docs/batch5-summary.md`
- `docs/batch6-summary.md`

## Contributing

This is a personal project. There is no external contribution process.

## License

Not yet decided. Until a license file is added, all rights are reserved.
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
    │   └── voter-service/             Voter profiles, verification, turnout
    ├── infrastructure/                Local Docker infrastructure
    │   ├── docker-compose.yml         Postgres and Redis
    │   └── postgres-init/             One-time DB provisioning SQL
    ├── docs/                          Design, security, operational docs
    │   ├── batch4-summary.md
    │   └── batch5-summary.md
    ├── .env.example                   Environment variable template
    ├── .gitignore
    └── README.md

The React Native client (`voting-app/`) is added in a later phase.
The API Gateway, Ballot, Tally, Live Results, Notification, and Audit
services are added in later batches.

## Backend module status

| Module | Purpose | Status | Tests |
|---|---|---|---|
| `votingapp-common` | Shared enums, DTOs, events, constants | Complete (Batch 1) | 16 |
| `identity-service` | App Identity Number issuance, internal verify | Complete (Batch 5.3a) | 24 |
| `auth-service` | Login, JWT, OTP, session, recovery, admin assignments | Complete (Batch 4.7) | 100 |
| `election-service` | Election cycles, offices, parties | Complete (Batch 4.3) | 38 |
| `candidate-service` | Candidate registration and approval | Complete (Batch 4.6) | 29 |
| `voter-service` | Voter profiles, verification, turnout stats | Complete (Batch 5.4) | 39 |
| `ballot-service` | Ballot generation and vote casting | Not started | — |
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
- `voter-service`: 13 unit + 8 MockWebServer client + 18 MockMvc integration = 39.

Total across the reactor as of Batch 5.5: **246 tests, all passing.**

## Prerequisites

- **JDK 17** — required by the parent POM's `<release>` element. Verify with
  `java -version`.
- **Maven 3.9+** — verify with `mvn -version`.
- **Docker Desktop** — required for local PostgreSQL, Redis, and for the
  Testcontainers integration tests. Docker Desktop must be running before
  you start any service or run `mvn test`.

### Windows note

If your shell's default `java` is a different JDK from the one Maven uses,
you will see confusing errors. Verify both:

    java -version
    mvn -version

The version reported by `mvn -version` (not by `java -version`) is the one
Maven compiles with. Both should be 17.x for this project.

### Testcontainers and Docker Desktop

Testcontainers 1.21.4 or newer is required for compatibility with Docker
Desktop 25+. The parent POM pins `testcontainers.version` accordingly. If
Testcontainers reports "Could not find a valid Docker environment" or
sends a `400 Bad Request` to the Docker API, first confirm Docker Desktop
is running, then confirm the Testcontainers version in `backend/pom.xml`.

### Docker memory

Integration tests start one Postgres container per test class (five
services × multiple test classes). Docker Desktop default memory (3.77 GiB
on a fresh install) can be tight. If integration tests fail with
`Container startup failed` or the JVM dies during the run, increase Docker
Desktop's memory allocation to at least **6 GiB** via
**Settings → Resources → Advanced → Memory**.

**Do not run `mvn test` in two terminals at once.** Each invocation starts
10+ Postgres containers. Two parallel runs exhaust Docker's memory and slow
each other down to hours. If a test run hangs, Ctrl+C it and run
`docker container prune -f` to clean up abandoned Testcontainers containers.

## Building and testing

From `backend/`:

    mvn -q -DskipTests clean install
    mvn test

Expected at the end of Batch 5.5 (with Docker running):

    votingapp-common    Tests run: 16,  Failures: 0, Errors: 0, Skipped: 0
    identity-service    Tests run: 24,  Failures: 0, Errors: 0, Skipped: 0
    auth-service        Tests run: 100, Failures: 0, Errors: 0, Skipped: 0
    election-service    Tests run: 38,  Failures: 0, Errors: 0, Skipped: 0
    candidate-service   Tests run: 29,  Failures: 0, Errors: 0, Skipped: 0
    voter-service       Tests run: 39,  Failures: 0, Errors: 0, Skipped: 0
    Total               246 tests, all passing

Tests marked with Testcontainers will fail if Docker is not running. That
is intentional — they verify Flyway migrations, JPA mappings, and Redis
operations against real services, and silently skipping them removes the
only automated check of those paths.

## Local infrastructure

PostgreSQL and Redis run in Docker containers defined in
`infrastructure/docker-compose.yml`. Kafka and other infrastructure are
added in later batches as the services that need them are built.

### Start infrastructure

    cd infrastructure
    docker compose up -d
    docker compose ps

Expected output from `docker compose ps`:

    NAME              IMAGE                   STATUS
    voting-postgres   postgres:16.3-alpine    Up ... (healthy)
    voting-redis      redis:7.2-alpine        Up ... (healthy)

The first time the Postgres container is created,
`postgres-init/01-create-databases.sql` runs and provisions per-service
databases (`identity`, `auth`, `election`, `candidate`, `voter`). To reset
everything:

    docker compose down -v
    docker compose up -d

`down -v` deletes the data volumes and re-runs the init script.

### Stop infrastructure

    docker compose down         # keeps data
    docker compose down -v      # deletes data

### Connect to a database

    docker exec -it voting-postgres psql -U voting -d identity
    docker exec -it voting-postgres psql -U voting -d auth
    docker exec -it voting-postgres psql -U voting -d election
    docker exec -it voting-postgres psql -U voting -d candidate
    docker exec -it voting-postgres psql -U voting -d voter

### Connect to Redis

    docker exec -it voting-redis redis-cli

The Postgres container creates a single superuser named `voting` with
password `voting`. That user owns all service databases. Batch 10 will
replace this with per-service users and least-privilege grants for
production deployments; for local development, a single user is fine.

### Note on PostgreSQL version

The container image is `postgres:16.3-alpine`. Flyway 10.17.3 officially
supports up to PostgreSQL 16. If your Docker instance reports a newer
PostgreSQL version (e.g. 18.x), Flyway will log a warning but still
migrate. Investigate before deploying beyond local development.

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
- `GET /admin/assignments/{adminId}/has-scope` (internal, SUPER_ADMIN only,
  called by candidate-service)

`DevDataSeeder` creates `superadmin` / `admin` on first startup under the
`dev` profile. **Never** create this account in production.

### Election-service (port 8084)

Endpoints:
- `POST /elections`, `GET /elections`, `GET /elections/{id}`,
  `POST /elections/{id}/force-close`
- `POST /offices`, `GET /offices?electionCycleId=...` or
  `?jurisdictionLevel=...&jurisdictionValue=...`
- `POST /parties`, `GET /parties`

`ElectionCloseJob` runs every 60 seconds: `SCHEDULED` → `ACTIVE` when start
time passes; `ACTIVE` → `CLOSED` when end time passes. Uses atomic SQL
UPDATE, safe for concurrent instances.

### Candidate-service (port 8085)

Endpoints:
- `POST /candidates` (ADMIN, scope verified via auth-service)
- `GET /candidates?officeId=...`
- `POST /candidates/{id}/approve` (SUPER_ADMIN)
- `POST /candidates/{id}/reject` (SUPER_ADMIN, reason required)

Requires auth-service running and reachable at `AUTH_SERVICE_URL`.

### Voter-service (port 8086)

Endpoints:
- `GET /voters/me` (VOTER only)
- `GET /voters/pending-review` (ADMIN or SUPER_ADMIN)
- `POST /voters/{id}/decision` (ADMIN or SUPER_ADMIN, reason required for REJECT)
- `GET /voters/stats?state=&lga=` (any authenticated)

Requires identity-service running and reachable at `IDENTITY_SERVICE_URL`,
plus the shared `IDENTITY_SERVICE_TOKEN` configured on both sides.

### Authentication model for downstream services

**Only `auth-service` validates JWTs.** All other services
(`election-service`, `candidate-service`, `voter-service`) trust two HTTP
headers that the API Gateway (Batch 9) will set:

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

- **Every `.java` file must start with a `package` declaration.** Missing
  package compiles into the default package, cannot see named-package classes.
- **Enums** live in `votingapp-common` if shared across services, or in the
  service's own `enums/` if service-local. Never duplicate an enum across
  services.
- **Entities** never cross module boundaries.
- **DTO suffixes** — request DTOs end in `Request`, response DTOs end in
  `Response`. Entities carry no suffix.
- **REST paths** — plural nouns, kebab-case for multi-word segments.
- **Kafka topics** — lowercase, dot-separated, `<domain>.<event>`.
- **Service interfaces** live in `service/`. Implementations live in
  `service/impl/` with an `Impl` suffix.
- **Flyway owns the schema.** Hibernate runs with `ddl-auto: validate`.
- **Swagger** is enabled only in the `dev` profile.
- **Secrets** — never commit real secrets. Environment variables locally,
  Kubernetes Secrets in deployment.
- **The parent POM's compiler plugin must not declare
  `<annotationProcessorPaths>`.**
- **Test files must end in `Test`, not `IT`.** Surefire only discovers
  `*Test`, `Test*`, `*Tests`, `*TestCase`.
- **Testcontainers for integration tests.** Each test class starts its own
  container(s). Do not run `mvn test` in parallel from two terminals.
- **Use `MockMvc` for HTTP-layer tests, not `TestRestTemplate`.** JDK's
  `HttpURLConnection` fails on 401-with-streamed-body.
- **Use `MockWebServer` for testing `WebClient` / `RestTemplate` clients.**
  Real HTTP responses catch URL, header, and JSON-parsing bugs that mocked
  clients miss.
- **Every service that injects `SecureRandom` or `Clock` must declare the
  corresponding `@Bean`.**
- **`@ConfigurationPropertiesScan` is required** on the application class for
  any `@ConfigurationProperties` record to bind.
- **`@ExceptionHandler` must be unique per exception type across
  `@ControllerAdvice` classes.** Two handlers for the same type cause
  ambiguity.
- **Every `GlobalExceptionHandler` with `@ExceptionHandler(Exception.class)`
  must also have an explicit `@ExceptionHandler(ResponseStatusException.class)`**,
  or controllers cannot return custom 4xx statuses via
  `ResponseStatusException`.
- **Lazy JPA associations accessed outside a transaction throw
  `LazyInitializationException`.** Use `JOIN FETCH` when mapping to DTOs
  outside the `@Transactional` scope.
- **Cross-service references use UUIDs, not foreign keys.**
- **Downstream services trust `X-User-*` headers set by the gateway.**
- **Cross-service clients fail closed.** If the dependency is down or slow,
  deny the operation rather than allowing it silently.
- **Every service's `application.yml` specifies the service's own port.**

## Security posture

- Access tokens are short-lived (default 15 minutes); refresh tokens rotate.
- JWT signing uses HS256. Migration to RS256 comes in Batch 9 with key
  rotation.
- Refresh tokens are stored **hashed** in Redis (SHA-256).
- OTPs are stored **hashed** in Redis (SHA-256), 5-minute TTL, 5-attempt limit.
- Passwords are BCrypt cost factor 12.
- One active session per user. New login on another device returns 409 with
  `forceLogout=true` retry option.
- Biometric authentication is challenge-response, hardware-backed. **Not yet
  implemented** — the recovery flow's `confirmBiometric` trusts the caller.
- `vote.cast` events will carry an opaque `ballotToken`, never a `voterId`
  (enforced by test in `votingapp-common`).
- Notification and Audit services will not subscribe to `vote.cast` or
  `tally.updated` (enforced by future architecture test).
- Aggregated results are public; individual ballots are never exposed.
- `/identity/verify` requires `X-Service-Token` matching
  `IDENTITY_SERVICE_TOKEN`. Constant-time comparison. Fail-closed if
  unconfigured.
- **Downstream services do not validate JWTs.** They trust `X-User-Id` /
  `X-User-Role` headers, set by the gateway. Until Batch 9, downstream
  services must not be reachable from the public internet.
- **`candidate-service` verifies admin scope via auth-service.**
  **`voter-service` verifies AIN via identity-service.** Both fail closed.
- **Facial verification is not implemented.** `identity-service` returns
  `MANUAL_REVIEW` for every name-matching identity check; a human must
  compare selfies.

Full threat model: `docs/security-threat-model.md` (added in Batch 11).

## Documentation

Design and security documentation lives in `docs/`. Full contents added
in Batch 11. Until then, refer to:

- `docs/requirements-traceability.md` (planned)
- `docs/architecture-overview.md` (planned)
- `docs/architecture-decisions.md` (planned — records every non-obvious
  decision including: age-gate change, vote unlinkability, recovery
  biometric verification deferral, gateway-header trust model, fail-closed
  cross-service scope check, and the D6/D7/D8 decisions of Batch 5)
- `docs/security-threat-model.md` (planned)
- `docs/voting-integrity-limitations.md` (planned)
- `docs/batch4-summary.md` (added in Batch 4.8)
- `docs/batch5-summary.md` (added in Batch 5.5)

## Contributing

This is a personal project. There is no external contribution process.
For your own use, fork and adapt.

## License

Not yet decided. Until a license file is added, all rights are reserved.
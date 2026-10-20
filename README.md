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
    │   ├── identity-service/          App Identity Number issuance
    │   ├── auth-service/              Login, JWT, OTP, sessions, recovery
    │   ├── election-service/          Election cycles, offices, parties
    │   └── candidate-service/         Candidate registration and approval
    ├── infrastructure/                Local Docker infrastructure
    │   ├── docker-compose.yml         Postgres and Redis
    │   └── postgres-init/             One-time DB provisioning SQL
    ├── docs/                          Design, security, operational docs
    ├── .env.example                   Environment variable template
    ├── .gitignore
    └── README.md

The React Native client (`voting-app/`) is added in a later phase.
The API Gateway, Voter, Ballot, Tally, Live Results, Notification, and
Audit services are added in later batches.

## Backend module status

| Module | Purpose | Status | Tests |
|---|---|---|---|
| `votingapp-common` | Shared enums, DTOs, events, constants | Complete (Batch 1) | 16 |
| `identity-service` | App Identity Number issuance | Complete (Batch 2.5) | 18 |
| `auth-service` | Login, JWT, OTP, session, recovery | Complete (Batch 3.4) | 96 |
| `election-service` | Election cycles, offices, parties | Complete (Batch 4.3) | 38 |
| `candidate-service` | Candidate registration and approval | Services complete (Batch 4.5); controllers in Batch 4.6 | 10 |
| `voter-service` | Voter profiles and verification | Not started | — |
| `ballot-service` | Ballot generation and vote casting | Not started | — |
| `tally-service` | Hash-chained tally aggregation | Not started | — |
| `live-results-service` | Real-time aggregate results | Not started | — |
| `notification-service` | Email and SMS dispatch | Not started | — |
| `audit-service` | Append-only audit log | Not started | — |
| `api-gateway` | Single entry point and routing | Not started | — |

Test count breakdowns:

- `identity-service`: 15 unit + 3 Testcontainers integration = 18.
- `auth-service`: 73 unit + 23 Testcontainers + MockMvc integration = 96.
- `election-service`: 17 unit + 21 MockMvc integration = 38.
- `candidate-service`: 10 unit = 10 (controllers and HTTP integration
  tests arrive in Batch 4.6).

Total across the reactor as of Batch 4.5: **178 tests, all passing.**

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

The `auth-service` and `election-service` integration tests start one
Postgres container per test class, four and three classes respectively.
Docker Desktop default memory (3.77 GiB on a fresh install) can be tight.
If integration tests fail with `Container startup failed` or the JVM dies
during the run, increase Docker Desktop's memory allocation to at least
6 GiB via **Settings → Resources → Advanced → Memory**.

## Building and testing

From `backend/`:

    mvn -q -DskipTests clean install
    mvn test

Expected at the end of Batch 4.5 (with Docker running):

    votingapp-common    Tests run: 16, Failures: 0, Errors: 0, Skipped: 0
    identity-service    Tests run: 18, Failures: 0, Errors: 0, Skipped: 0
    auth-service        Tests run: 96, Failures: 0, Errors: 0, Skipped: 0
    election-service    Tests run: 38, Failures: 0, Errors: 0, Skipped: 0
    candidate-service   Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
    Total               178 tests, all passing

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
databases (`identity`, `auth`, `election`, `candidate`). To reset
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

## Running `identity-service` locally

Prerequisites: PostgreSQL is running, Docker Desktop is healthy.

### From IntelliJ

1. Open `backend/identity-service/src/main/java/com/votingapp/identity/IdentityServiceApplication.java`.
2. Right-click → **Run 'IdentityServiceApplication'**.
3. In the run configuration, set **Active profiles** to `dev`.
4. Re-run.

### From the terminal

    cd backend
    mvn -pl identity-service spring-boot:run -Dspring-boot.run.profiles=dev

### Verify

    curl http://localhost:8082/actuator/health
    # {"status":"UP"}

Swagger UI (dev profile only):

    http://localhost:8082/swagger-ui/index.html

### Sample call

    POST http://localhost:8082/identity/register
    Content-Type: application/json

    {
      "fullName": "Ada Nwosu",
      "dateOfBirth": "1995-03-15",
      "stateOfOrigin": "LAGOS",
      "lgaOfOrigin": "Ikeja",
      "stateOfResidence": "LAGOS",
      "email": "ada.nwosu@example.com",
      "selfieRef": "selfie://demo/ada"
    }

Response: `201 Created` with an `appIdentityNumber` beginning with `AIN-`.

## Running `auth-service` locally

Prerequisites: PostgreSQL and Redis are running, Docker Desktop is healthy.

### From IntelliJ

1. Open `backend/auth-service/src/main/java/com/votingapp/auth/AuthServiceApplication.java`.
2. Right-click → **Run 'AuthServiceApplication'**.
3. Set **Active profiles** to `dev` in the run configuration.
4. Re-run.

### From the terminal

    cd backend
    mvn -pl auth-service spring-boot:run -Dspring-boot.run.profiles=dev

### What the dev profile does

- Enables Swagger UI on `http://localhost:8083/swagger-ui/index.html`.
- Runs `DevDataSeeder`, which creates the Super Admin account
  `superadmin` / `admin` on first startup. This account exists only because
  the `dev` profile is active; it is not created in any other profile.
- Raises log levels to `DEBUG` for `com.votingapp` and `org.hibernate.SQL`.

### Available endpoints (Batch 3.4)

Authentication:
- `POST /auth/login`
- `POST /auth/refresh`
- `POST /auth/logout`
- `POST /auth/otp/verify`

Account recovery:
- `POST /auth/recovery/start`
- `POST /auth/recovery/confirm-otp`
- `POST /auth/recovery/confirm-biometric`
- `POST /auth/recovery/complete`

Admin assignment (requires SUPER_ADMIN):
- `POST /admin/assignments`
- `GET /admin/assignments/{adminId}`
- `DELETE /admin/assignments/{id}`

### Verify (Batch 3.4)

    curl http://localhost:8083/actuator/health
    # {"status":"UP"}

Open Swagger UI at `http://localhost:8083/swagger-ui/index.html` to
exercise the endpoints. Use the dev Super Admin credentials:

    POST /auth/login
    {
      "loginId": "superadmin",
      "password": "admin",
      "deviceId": "dev-test-device",
      "forceLogout": false
    }

Response contains `accessToken`, `refreshToken`, `sessionId`, and `role`.
Use `Authorization: Bearer <accessToken>` for authenticated endpoints.

Check the dev Super Admin account exists in the `auth` database:

    docker exec -it voting-postgres psql -U voting -d auth -c "SELECT login_id, role, status FROM user_account;"

Expected: one row with `login_id=superadmin`, `role=SUPER_ADMIN`,
`status=ACTIVE`.

### Configuration

`auth-service` reads environment variables with sensible defaults
(defined in `src/main/resources/application.yml`):

| Variable | Default | Purpose |
|---|---|---|
| `AUTH_PORT` | `8083` | HTTP port |
| `AUTH_DB_URL` | `jdbc:postgresql://localhost:5432/auth` | JDBC URL |
| `AUTH_DB_USER` | `voting` | Database user |
| `AUTH_DB_PASSWORD` | `voting` | Database password |
| `REDIS_HOST` | `localhost` | Redis host |
| `REDIS_PORT` | `6379` | Redis port |
| `JWT_SIGNING_KEY` | *(blank)* | HMAC secret, ≥32 bytes. If blank, an ephemeral random key is generated at startup (development only). |
| `AUTH_DEV_LOG_OTP` | `false` | If true, OTP plaintext is logged at WARN. Development only. |

### Behavior of key settings

- **`JWT_SIGNING_KEY` blank** → on startup, `JwtService` logs a loud WARN
  and generates an ephemeral random secret. All tokens become invalid on
  restart. Acceptable for dev; never for production.
- **`AUTH_DEV_LOG_OTP=false`** — OTP plaintext is not returned or logged.
  This is the production-safe default. When testing the OTP flow manually
  without an email server, set `AUTH_DEV_LOG_OTP=true` for the dev profile.
- **`app.recovery.cooling-off`** — duration between `confirmBiometric` and
  `completeRecovery` in the account recovery flow. Default `PT24H`
  (24 hours). For faster manual testing, override in the `dev` profile.

## Running `election-service` locally

Prerequisites: PostgreSQL is running, Docker Desktop is healthy.

### From IntelliJ

1. Open `backend/election-service/src/main/java/com/votingapp/election/ElectionServiceApplication.java`.
2. Right-click → **Run 'ElectionServiceApplication'**.
3. Set **Active profiles** to `dev` in the run configuration.
4. Re-run.

### From the terminal

    cd backend
    mvn -pl election-service spring-boot:run -Dspring-boot.run.profiles=dev

### What the dev profile does

- Enables Swagger UI on `http://localhost:8084/swagger-ui/index.html`.
- Raises log levels to `DEBUG` for `com.votingapp` and `org.hibernate.SQL`.

### Available endpoints (Batch 4.3)

Election cycles:
- `POST /elections` (SUPER_ADMIN)
- `GET /elections` (any authenticated user, optional `?status=` filter)
- `GET /elections/{id}` (any authenticated user)
- `POST /elections/{id}/force-close` (SUPER_ADMIN, reason required)

Offices:
- `POST /offices` (SUPER_ADMIN)
- `GET /offices?electionCycleId=...` (any authenticated user)
- `GET /offices?jurisdictionLevel=...&jurisdictionValue=...` (any authenticated user)

Parties:
- `POST /parties` (SUPER_ADMIN)
- `GET /parties` (any authenticated user)

### Authentication model (development)

`election-service` does **not** validate JWTs. It trusts two HTTP headers
that, in production, are set by the API Gateway:

- `X-User-Id` — UUID of the authenticated user
- `X-User-Role` — `SUPER_ADMIN`, `ADMIN`, or `VOTER`

**This is a deliberate design choice.** The API Gateway (Batch 9) will:

1. Validate the JWT with `auth-service`'s public key
2. Strip any inbound `X-User-*` headers supplied by clients
3. Set the authenticated `X-User-*` headers based on the JWT's claims
4. Forward the request to the downstream service

**Until Batch 9 deploys the gateway, election-service must not be exposed
to the public internet.** In development, any client can forge the headers
and be authenticated.

### Verify (Batch 4.3)

    curl http://localhost:8084/actuator/health
    # {"status":"UP"}

Open Swagger UI at `http://localhost:8084/swagger-ui/index.html`. To
authenticate against it, use Swagger's "Authorize" button and supply the
`X-User-Id` and `X-User-Role` headers manually. Example for SUPER_ADMIN:

    X-User-Id: 00000000-0000-0000-0000-000000000001
    X-User-Role: SUPER_ADMIN

Or use `curl` directly:

    curl -X POST http://localhost:8084/elections \
      -H "Content-Type: application/json" \
      -H "X-User-Id: 00000000-0000-0000-0000-000000000001" \
      -H "X-User-Role: SUPER_ADMIN" \
      -d '{"year":2027,"startDateTime":"2027-06-01T00:00:00Z","endDateTime":"2027-06-15T00:00:00Z"}'

Expected: `201 Created` with a JSON body containing the cycle `id`,
`status: SCHEDULED`, and the timestamps.

### Configuration

`election-service` reads environment variables with sensible defaults
(defined in `src/main/resources/application.yml`):

| Variable | Default | Purpose |
|---|---|---|
| `ELECTION_PORT` | `8084` | HTTP port |
| `ELECTION_DB_URL` | `jdbc:postgresql://localhost:5432/election` | JDBC URL |
| `ELECTION_DB_USER` | `voting` | Database user |
| `ELECTION_DB_PASSWORD` | `voting` | Database password |

### Behavior of key settings

- **`ElectionCloseJob`** — runs every 60 seconds. Transitions cycles from
  `SCHEDULED` to `ACTIVE` when start time passes, and from `ACTIVE` to
  `CLOSED` when end time passes. Runs via atomic SQL UPDATE, so multi-instance
  deployments are safe.
- **Force-close** requires a reason and records `closedAt`, `closedBy`,
  `closeReason`, `closureKind=FORCED`. Scheduled close records
  `closureKind=SCHEDULED` with no closer.

## Running `candidate-service` locally

Prerequisites: PostgreSQL is running, Docker Desktop is healthy.

### From IntelliJ

1. Open `backend/candidate-service/src/main/java/com/votingapp/candidate/CandidateServiceApplication.java`.
2. Right-click → **Run 'CandidateServiceApplication'**.
3. Set **Active profiles** to `dev` in the run configuration.
4. Re-run.

### From the terminal

    cd backend
    mvn -pl candidate-service spring-boot:run -Dspring-boot.run.profiles=dev

### What the dev profile does

- Enables Swagger UI on `http://localhost:8085/swagger-ui/index.html`.
- Raises log levels to `DEBUG` for `com.votingapp` and `org.hibernate.SQL`.

### Available endpoints (Batch 4.5)

**Controllers arrive in Batch 4.6.** As of Batch 4.5, `candidate-service`
exposes only `/actuator/health` and `/actuator/info`. The service layer is
implemented and tested, but not yet exposed over HTTP.

Endpoints planned for 4.6:
- `POST /candidates` (ADMIN, scoped to office via auth-service)
- `GET /candidates?officeId=...` (any authenticated user)
- `POST /candidates/{id}/approve` (SUPER_ADMIN)
- `POST /candidates/{id}/reject` (SUPER_ADMIN, reason required)

### Verify (Batch 4.5)

    curl http://localhost:8085/actuator/health
    # {"status":"UP"}

Check the `candidate` database exists:

    docker exec -it voting-postgres psql -U voting -d candidate -c "\dt"

Expected: `candidate`, `flyway_schema_history` tables.

### Cross-service dependencies

`candidate-service` calls two other services:

- **`auth-service`** — to verify that an ADMIN is scoped to the office they
  are registering a candidate for. This uses the (upcoming) endpoint
  `GET /admin/assignments/{adminId}/has-scope?scopeType=OFFICE&scopeValue={officeId}`,
  added to auth-service in Batch 4.7. Until then, `AuthServiceClientImpl`
  fails closed: if the endpoint is missing (404), the client returns false,
  and registration is denied. This is deliberate — an admin whose scope
  cannot be verified cannot register candidates.

- **`election-service`** — not called at present. If cross-service validation
  of office or party existence is needed in a later batch, a similar client
  will be added.

### Configuration

`candidate-service` reads environment variables with sensible defaults
(defined in `src/main/resources/application.yml`):

| Variable | Default | Purpose |
|---|---|---|
| `CANDIDATE_PORT` | `8085` | HTTP port |
| `CANDIDATE_DB_URL` | `jdbc:postgresql://localhost:5432/candidate` | JDBC URL |
| `CANDIDATE_DB_USER` | `voting` | Database user |
| `CANDIDATE_DB_PASSWORD` | `voting` | Database password |
| `AUTH_SERVICE_URL` | `http://localhost:8083` | Base URL for auth-service |
| `ELECTION_SERVICE_URL` | `http://localhost:8084` | Base URL for election-service |

### Behavior of key settings

- **`app.services.auth.timeout`** — 5 seconds by default. If auth-service
  takes longer to respond to a scope check, the registration request fails
  (fail-closed).
- **Duplicate prevention** — a candidate with the same name, party, and
  office in the same election cycle cannot be registered twice. This is
  enforced both at the application level and by a database unique index
  on `(election_cycle_id, office_id, party_id, lower(name))`.

## Development conventions

- **Every `.java` file must start with a `package` declaration.** A missing
  `package` line compiles the class into the default package, where it
  cannot see any named-package class. This caused a two-hour debugging
  detour during Batch 2. Never omit it.
- **Enums** live in `votingapp-common`. Never redeclare an enum in a
  service module. A later architecture test will enforce this.
- **Entities** never cross module boundaries. Services share DTOs and
  events, not JPA entities.
- **DTO suffixes** — request DTOs end in `Request`, response DTOs end in
  `Response`. Entities carry no suffix.
- **REST paths** — plural nouns, kebab-case for multi-word segments.
- **Kafka topics** — lowercase, dot-separated, `<domain>.<event>`. Constant
  names in `KafkaTopics`.
- **Service interfaces** live in `service/`. Implementations live in
  `service/impl/` with an `Impl` suffix.
- **Flyway** owns the schema. Hibernate runs with `ddl-auto: validate`.
- **Swagger** is enabled only in the `dev` profile.
- **Secrets** — never commit real secrets. Use environment variables
  locally and Kubernetes Secrets in deployment.
- **The parent POM's compiler plugin must not declare
  `<annotationProcessorPaths>`.** This disables automatic annotation
  processor discovery and can break the test compiler classpath.
- **Test files must end in `Test`, not `IT`.** Surefire only discovers
  `*Test`, `Test*`, `*Tests`, `*TestCase`. Files ending in `IT` are for
  the Failsafe plugin (used at `mvn verify`), which we do not use.
- **Testcontainers for integration tests.** Each test class that needs a
  database or Redis starts its own container. Tests are independent and
  safe to run in parallel.
- **Use `MockMvc` for HTTP-layer tests, not `TestRestTemplate`.** With
  `TestRestTemplate` and JDK's `HttpURLConnection`, a 401 response after
  a streamed body throws `ResourceAccessException: cannot retry due to
  server authentication, in streaming mode`. `MockMvc` runs requests
  through the real MVC stack in-process without an actual HTTP client.
- **Every service that injects `SecureRandom` or `Clock` must declare the
  corresponding `@Bean` in its `@SpringBootApplication` class.** Spring
  does not auto-provide these.
- **When a service uses `@ConfigurationProperties`, the application class
  must have `@ConfigurationPropertiesScan`.** Without it, Spring will not
  register the property class as a bean.
- **`@ExceptionHandler` methods must be unique per exception type across
  all `@ControllerAdvice` classes.** Two handlers for the same exception
  type cause `Ambiguous @ExceptionHandler method mapped` at startup, or
  silent undefined behavior at runtime. `IllegalStateException` is
  handled by `AuthExceptionHandler` in `auth-service` (with message-based
  branching for permission failures → 403 vs conflicts → 409) and is
  deliberately absent from `GlobalExceptionHandler`. In `election-service`
  and `candidate-service`, `IllegalStateException` is handled once in
  `GlobalExceptionHandler` (returns 409).
- **Lazy-loaded JPA associations accessed outside a transaction throw
  `LazyInitializationException`.** Use `JOIN FETCH` in the repository
  query when a service method's return value is mapped to a DTO outside
  the service's `@Transactional` scope.
- **Cross-service references use UUIDs, not foreign keys.** `closed_by`
  in `election_cycle` and `party_id`, `office_id`, `election_cycle_id` in
  `candidate` store UUIDs from other services, with no database-level
  foreign keys. Cross-service FKs would defeat independent service
  ownership.
- **Downstream services trust `X-User-*` headers set by the gateway.**
  Do not parse JWTs in `election-service`, `candidate-service`, or any
  downstream service. Only the API Gateway validates tokens.
- **Cross-service clients fail closed.** `AuthServiceClientImpl` returns
  `false` if auth-service is unreachable, times out, or returns an
  unexpected response. The caller then denies the operation. Do not
  silently allow operations when a downstream check is unavailable.

## Security posture

- Access tokens are short-lived (default 15 minutes); refresh tokens rotate
  on every use; the previous refresh token is invalidated.
- JWT signing uses HS256. When the API Gateway arrives (Batch 9), we
  migrate to RS256 with key rotation. The migration invalidates all
  outstanding tokens, forcing re-login.
- Refresh tokens are stored **hashed** in Redis (SHA-256). The plaintext
  is never stored server-side.
- OTPs are stored **hashed** in Redis (SHA-256), expire in 5 minutes, and
  have a 5-attempt limit. Plaintext is never logged unless
  `AUTH_DEV_LOG_OTP=true` (dev only).
- Passwords are hashed with BCrypt cost factor 12.
- One active session per user. New login on another device returns 409
  with a specific error body; caller can retry with `forceLogout=true` to
  invalidate the previous session.
- Biometric authentication is challenge-response, hardware-backed. It is
  never `{ "biometricSuccess": true }` over the wire. **This is not yet
  implemented** — the recovery flow's `confirmBiometric` step is a
  placeholder that trusts the caller, per ADR-011 (deferred).
- `vote.cast` events carry an opaque `ballotToken`, never a `voterId`. A
  test in `votingapp-common` fails the build if anyone adds an
  identity-linking field to `VoteCastEvent`.
- Notification and Audit services must not subscribe to `vote.cast` or
  `tally.updated`. A later architecture test enforces this.
- Aggregated results are public; individual ballots are never exposed
  through any API, WebSocket, log, or notification.
- The internal `/identity/verify` endpoint that Voter Service will call
  (added in Batch 5) must not be exposed through the API Gateway and must
  be protected by service-to-service authentication.
- **Downstream services do not validate JWTs.** `election-service` and
  `candidate-service` trust `X-User-Id` and `X-User-Role` headers. In
  production, the API Gateway validates the JWT, strips any inbound
  `X-User-*` headers supplied by clients, and sets fresh values from the
  JWT claims. Before Batch 9, downstream services must not be reachable
  from the public internet.
- **`candidate-service` verifies admin scope via a cross-service call.**
  Registration is allowed only if `auth-service` confirms the caller is
  scoped to the target office. If the check fails (timeout, error, or a
  negative answer), the operation is denied.

Full threat model: `docs/security-threat-model.md` (added in Batch 11).

## Documentation

Design and security documentation lives in `docs/`. Full contents added
in Batch 11. Until then, refer to:

- `docs/requirements-traceability.md` (planned)
- `docs/architecture-overview.md` (planned)
- `docs/architecture-decisions.md` (planned — ADRs recording every
  non-obvious decision, including the age-gate change, vote unlinkability,
  recovery biometric verification deferral, the gateway-header trust
  model, and the fail-closed cross-service scope check)
- `docs/security-threat-model.md` (planned)
- `docs/voting-integrity-limitations.md` (planned — everything this system
  does **not** claim to do)

## Contributing

This is a personal project. There is no external contribution process.
For your own use, fork and adapt.

## License

Not yet decided. Until a license file is added, all rights are reserved.
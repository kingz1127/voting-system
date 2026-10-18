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
    │   └── identity-service/          App Identity Number issuance
    ├── infrastructure/                Local Docker infrastructure
    │   ├── docker-compose.yml         Postgres (services added per batch)
    │   └── postgres-init/             One-time DB provisioning SQL
    ├── docs/                          Design, security, operational docs
    ├── .env.example                   Environment variable template
    ├── .gitignore
    └── README.md

The React Native client (`voting-app/`) is added in a later phase.
The API Gateway, Auth, Election, Candidate, Voter, Ballot, Tally, Live
Results, Notification, and Audit services are added in later batches.

## Backend module status

| Module | Purpose | Status | Tests |
|---|---|---|---|
| `votingapp-common` | Shared enums, DTOs, events, constants | Complete (Batch 1) | 16 |
| `identity-service` | App Identity Number issuance | Complete (Batch 2.5) | 18 |
| `auth-service` | Login, JWT, OTP, session, recovery | Not started | — |
| `election-service` | Election cycles and offices | Not started | — |
| `candidate-service` | Candidate registration and approval | Not started | — |
| `voter-service` | Voter profiles and verification | Not started | — |
| `ballot-service` | Ballot generation and vote casting | Not started | — |
| `tally-service` | Hash-chained tally aggregation | Not started | — |
| `live-results-service` | Real-time aggregate results | Not started | — |
| `notification-service` | Email and SMS dispatch | Not started | — |
| `audit-service` | Append-only audit log | Not started | — |
| `api-gateway` | Single entry point and routing | Not started | — |

Test counts in `identity-service`: 15 unit tests + 3 Testcontainers
integration tests = 18.

## Prerequisites

- **JDK 17** — required by the parent POM's `<release>` element. Verify with
  `java -version`.
- **Maven 3.9+** — verify with `mvn -version`.
- **Docker Desktop** — required from Batch 2.5 onward for local
  PostgreSQL, and for the Testcontainers integration tests. Docker Desktop
  must be running before you start the service or run `mvn test`.

### Windows note

If your shell's default `java` is a different JDK from the one Maven uses,
you will see confusing errors. Verify both:

    java -version
    mvn -version

The version reported by `mvn -version` (not by `java -version`) is the one
Maven compiles with. Both should be 17.x for this project.

## Building and testing

From `backend/`:

    mvn -q -DskipTests clean install
    mvn test

Expected at the end of Batch 2.5 (with Docker running):

    votingapp-common    Tests run: 16, Failures: 0, Errors: 0, Skipped: 0
    identity-service    Tests run: 18, Failures: 0, Errors: 0, Skipped: 0
    Total               34 tests, all passing

The 3 Testcontainers-based tests in `identity-service` will fail if Docker
is not running. That is intentional — they verify the Flyway migration,
JPA mapping, and HTTP wiring against a real PostgreSQL, and silently
skipping them would remove the only automated check of those paths.

## Local infrastructure

PostgreSQL runs in a single Docker container defined in
`infrastructure/docker-compose.yml`. Redis and Kafka are added in later
batches as the services that need them are built.

### Start PostgreSQL

    cd infrastructure
    docker compose up -d
    docker compose ps

Expected output from `docker compose ps`: a container named
`voting-postgres` in status `Up ... (healthy)`.

The first time the container is created, `postgres-init/01-create-databases.sql`
runs and provisions the per-service databases (`identity`, `auth`). If you
need to reset the databases, delete the volume and start over:

    docker compose down -v
    docker compose up -d

`down -v` deletes the data volume and re-runs the init script.

### Stop PostgreSQL

    docker compose down         # keeps the data
    docker compose down -v      # deletes the data

### Connect to the database

    docker exec -it voting-postgres psql -U voting -d identity

The container creates a single PostgreSQL superuser named `voting` with
password `voting`. That user owns all service databases. Batch 10 will
replace this with per-service users and least-privilege grants for
production deployments; for local development, a single user is fine.

### Note on PostgreSQL version

The container image is `postgres:16.3-alpine`. Flyway 10.17.3 officially
supports up to PostgreSQL 16. If your Docker instance reports a newer
PostgreSQL version (e.g. 18.x), Flyway will log a warning but still
migrate. Investigate before deploying beyond local development.

## Running `identity-service` locally

Prerequisites: PostgreSQL is running (`docker compose up -d` from
`infrastructure/`), and Docker Desktop is healthy.

### Option A — from IntelliJ

1. Open `backend/identity-service/src/main/java/com/votingapp/identity/IdentityServiceApplication.java`.
2. Right-click in the class → **Run 'IdentityServiceApplication'**.
3. Open the run configuration (**Run → Edit Configurations…**), find
   **Active profiles** (unhide it via **Modify options → Active profiles**),
   set it to `dev`. Click **Apply → OK**.
4. Re-run.

### Option B — from the terminal

    cd backend
    mvn -pl identity-service spring-boot:run -Dspring-boot.run.profiles=dev

### Startup log

Expected on a healthy run:

    HikariPool-1 - Start completed.
    Database: jdbc:postgresql://localhost:5432/identity (PostgreSQL ...)
    Successfully applied 1 migration to schema "public", now at version v1
    Tomcat started on port 8082 (http)
    Started IdentityServiceApplication in X.Y seconds

### Verify it works

Health endpoint:

    curl http://localhost:8082/actuator/health
    # {"status":"UP"}

OpenAPI JSON (dev profile only):

    curl http://localhost:8082/v3/api-docs

Swagger UI (dev profile only):

    http://localhost:8082/swagger-ui/index.html

A sample successful call:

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

### Configuration

`identity-service` reads three environment variables with sensible
defaults (defined in `src/main/resources/application.yml`):

| Variable | Default | Purpose |
|---|---|---|
| `IDENTITY_PORT` | `8082` | HTTP port |
| `IDENTITY_DB_URL` | `jdbc:postgresql://localhost:5432/identity` | JDBC URL |
| `IDENTITY_DB_USER` | `voting` | Database user |
| `IDENTITY_DB_PASSWORD` | `voting` | Database password |

`.env.example` at the repo root lists these and the variables reserved
for later batches. Copy it to `.env` and fill in real values if you want
to override the defaults. `.gitignore` excludes `.env`.

## Development conventions

- **Every `.java` file must start with a `package` declaration.** A missing
  `package` line compiles the class into the default package, where it cannot
  see any named-package class. This caused a two-hour debugging detour during
  Batch 2. Never omit it.
- **Enums** live in `votingapp-common`. Never redeclare an enum in a service
  module. A later architecture test will enforce this.
- **Entities** never cross module boundaries. Services share DTOs and events,
  not JPA entities.
- **DTO suffixes** — request DTOs end in `Request`, response DTOs end in
  `Response`. Entities carry no suffix.
- **REST paths** — plural nouns, kebab-case for multi-word segments
  (e.g. `/voters/pending-review`).
- **Kafka topics** — lowercase, dot-separated, `<domain>.<event>`
  (e.g. `vote.cast`). Constant names in `KafkaTopics`.
- **Service interfaces** live in `service/`. Implementations live in
  `service/impl/` with an `Impl` suffix.
- **Flyway** owns the schema. Hibernate runs with `ddl-auto: validate`.
  Never rely on Hibernate to create or alter production tables.
- **Swagger** is enabled only in the `dev` profile. Production builds leave
  `springdoc.api-docs.enabled=false`.
- **Secrets** — never commit real secrets. Use environment variables
  locally and Kubernetes Secrets in deployment. `.env.example` lists
  required variables with placeholder values; `.env` is git-ignored.
- **The parent POM's compiler plugin must not declare
  `<annotationProcessorPaths>`.** Doing so disables automatic annotation
  processor discovery and can break the test compiler classpath. When
  MapStruct is actually needed, the module that uses it adds
  `mapstruct-processor` with `<scope>provided</scope>`.
- **Integration tests use Testcontainers**, not a shared database. Each
  test class that needs a database starts its own container and cleans up
  after itself. This makes tests independent and safe to run in parallel.

## Security posture

- Access tokens are short-lived; refresh tokens rotate.
- Biometric authentication is challenge-response, hardware-backed. It is
  never `{ "biometricSuccess": true }` over the wire.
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

Full threat model: `docs/security-threat-model.md` (added in Batch 11).

## Documentation

Design and security documentation lives in `docs/`. Full contents added
in Batch 11. Until then, refer to:

- `docs/requirements-traceability.md` (planned)
- `docs/architecture-overview.md` (planned)
- `docs/architecture-decisions.md` (planned — ADRs recording every
  non-obvious decision, including the age-gate change and the vote
  unlinkability design)
- `docs/security-threat-model.md` (planned)
- `docs/voting-integrity-limitations.md` (planned — everything this system
  does **not** claim to do)

## Contributing

This is a personal project. There is no external contribution process.
For your own use, fork and adapt.

## License

Not yet decided. Until a license file is added, all rights are reserved.
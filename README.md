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
    ├── docs/                          Design, security, and operational docs
    ├── .gitignore
    └── README.md

The React Native client (`voting-app/`) is added in a later phase.
The API Gateway, Auth, Election, Candidate, Voter, Ballot, Tally, Live
Results, Notification, and Audit services are added in later batches.

## Backend module status

| Module | Purpose | Status | Tests |
|---|---|---|---|
| `votingapp-common` | Shared enums, DTOs, events, constants | Complete (Batch 1) | 16 |
| `identity-service` | App Identity Number issuance | Complete (Batch 2) | 15 |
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

## Prerequisites

- **JDK 17** — required by the parent POM's `<release>` element. Verify with
  `java -version`.
- **Maven 3.9+** — verify with `mvn -version`.
- **Docker Desktop** — used from Batch 2.5 onward for PostgreSQL and Redis.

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

The first command compiles every module. The second runs every unit test.

Expected at the end of Batch 2:

    votingapp-common    Tests run: 16, Failures: 0, Errors: 0, Skipped: 0
    identity-service    Tests run: 15, Failures: 0, Errors: 0, Skipped: 0
    Total               31 tests, all passing

## Running `identity-service` locally

Requires a PostgreSQL database named `identity`. Instructions are added in
Batch 2.5. Until then, `mvn test` is the only supported way to exercise the
service.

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
  locally and Kubernetes Secrets in deployment. `.env.example` (added in
  Batch 10) lists required variables with placeholder values.
- **The parent POM's compiler plugin must not declare
  `<annotationProcessorPaths>`.** Doing so disables automatic annotation
  processor discovery and can break the test compiler classpath. When
  MapStruct is actually needed, the module that uses it adds
  `mapstruct-processor` with `<scope>provided</scope>`.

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
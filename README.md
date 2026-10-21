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
    │   ├── ballot-service/            Ballot generation and vote casting
    │   └── tally-service/             Vote aggregation and hash-chained tally
    ├── infrastructure/                Local Docker infrastructure
    │   ├── docker-compose.yml         Postgres, Redis, Kafka
    │   └── postgres-init/             One-time DB provisioning SQL
    ├── docs/                          Design, security, operational docs
    │   ├── batch4-summary.md
    │   ├── batch5-summary.md
    │   ├── batch6-summary.md
    │   └── batch7-summary.md
    ├── .env.example                   Environment variable template
    ├── .gitignore
    └── README.md

The React Native client (`voting-app/`) is added in a later phase.
The API Gateway, Live Results, Notification, and Audit services are added
in later batches.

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
| `tally-service` | Vote aggregation and hash-chained tally | Complete (Batch 7.5) | 24 |
| `live-results-service` | Real-time aggregate results | Not started | — |
| `notification-service` | Email and SMS dispatch | Not started | — |
| `audit-service` | Append-only audit log | Not started | — |
| `api-gateway` | Single entry point and routing | Not started | — |

Total across the reactor as of Batch 7.5: **310 tests, all passing.**

## Prerequisites

- **JDK 17** — required by the parent POM's `<release>` element.
- **Maven 3.9+** — verify with `mvn -version`.
- **Docker Desktop** — required for local PostgreSQL, Redis, Kafka, and
  for all Testcontainers integration tests.

### Windows note

If your shell's default `java` is a different JDK from the one Maven uses,
verify both:

    java -version
    mvn -version

The version reported by `mvn -version` is the one Maven compiles with.

### Docker memory

The full reactor now includes two Kafka Testcontainers
(`ballot-service`'s `OutboxPublisherTest` and `tally-service`'s
`EndToEndVotePipelineTest`), plus one Postgres container per test class
across eight services. Docker Desktop's default memory (3.77 GiB) is
not enough. Allocate at least **8 GiB** to Docker Desktop
(**Settings → Resources → Advanced → Memory**).

If the full reactor fails with `Container startup failed`, increase
Docker memory or run the failing module alone. Do not run `mvn test` in
two terminals simultaneously.

### Port 5432 conflict with local PostgreSQL

If a local PostgreSQL installation is running on port 5432, it will
conflict with the Docker Postgres container. Stop the local service
before starting Docker:

    # Windows (as Administrator)
    net stop postgresql-x64-18

Verify with `netstat -ano | findstr :5432` — one LISTENING entry only.

## Building and testing

From `backend/`:

    mvn -q -DskipTests clean install
    mvn test

Expected at end of Batch 7.5 (with Docker running, 8 GiB allocated):

    votingapp-common    Tests run: 16
    identity-service    Tests run: 24
    auth-service        Tests run: 100
    election-service    Tests run: 38
    candidate-service   Tests run: 29
    voter-service       Tests run: 45
    ballot-service      Tests run: 34
    tally-service       Tests run: 24
    Total               310 tests, all passing

The full reactor takes 15–35 minutes depending on machine speed, because
two test classes start Kafka containers (30–60s each).

## Local infrastructure

PostgreSQL, Redis, and Kafka run in Docker containers defined in
`infrastructure/docker-compose.yml`.

### Start infrastructure

    cd infrastructure
    docker compose up -d
    docker compose ps

Expected output: `voting-postgres`, `voting-redis`, `voting-kafka` all
`Up ... (healthy)`.

### Apply migrations

Migrations run automatically when a service starts. To run them without
starting a service:

    cd backend
    mvn -pl <service> flyway:migrate \
      -Dflyway.url=jdbc:postgresql://localhost:5432/<db> \
      -Dflyway.user=voting -Dflyway.password=voting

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

## Running services locally

Each service has a `dev` profile that enables Swagger UI and DEBUG logging.

    cd backend
    mvn -pl <service-name> spring-boot:run -Dspring-boot.run.profiles=dev

### Ports

| Service | Port | Health | Swagger (dev) |
|---|---|---|---|
| identity-service | 8082 | `/actuator/health` | `/swagger-ui/index.html` |
| auth-service | 8083 | `/actuator/health` | `/swagger-ui/index.html` |
| election-service | 8084 | `/actuator/health` | `/swagger-ui/index.html` |
| candidate-service | 8085 | `/actuator/health` | `/swagger-ui/index.html` |
| voter-service | 8086 | `/actuator/health` | `/swagger-ui/index.html` |
| ballot-service | 8087 | `/actuator/health` | `/swagger-ui/index.html` |
| tally-service | 8088 | `/actuator/health` | `/swagger-ui/index.html` |

### Endpoints

#### identity-service (8082)
- `POST /identity/register` (public) — issue an App Identity Number
- `POST /identity/verify` (internal, requires `X-Service-Token` header)

#### auth-service (8083)
- `POST /auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/otp/verify`
- `POST /auth/recovery/start`, `/confirm-otp`, `/confirm-biometric`, `/complete`
- `POST /admin/assignments`, `GET /admin/assignments/{adminId}`, `DELETE /admin/assignments/{id}`
- `GET /admin/assignments/{adminId}/has-scope` (internal)

#### election-service (8084)
- `POST /elections`, `GET /elections`, `GET /elections/{id}`, `POST /elections/{id}/force-close`
- `POST /offices`, `GET /offices?electionCycleId=...` or `?jurisdictionLevel=...&jurisdictionValue=...`
- `POST /parties`, `GET /parties`

#### candidate-service (8085)
- `POST /candidates` (ADMIN, scope verified via auth-service)
- `GET /candidates?officeId=...`
- `POST /candidates/{id}/approve` (SUPER_ADMIN)
- `POST /candidates/{id}/reject` (SUPER_ADMIN, reason required)

#### voter-service (8086)
- `GET /voters/me` (VOTER only)
- `GET /voters/pending-review` (ADMIN or SUPER_ADMIN)
- `POST /voters/{id}/decision` (ADMIN or SUPER_ADMIN, reason required for REJECT)
- `GET /voters/stats?state=&lga=` (any authenticated)

#### ballot-service (8087)
- `GET /ballot/me?electionCycleId=...` (VOTER only)
- `POST /votes` (VOTER only)

#### tally-service (8088)
- `GET /tally/{officeId}?electionCycleId=...` (any authenticated)
- `GET /tally/{officeId}/export?electionCycleId=...` (any authenticated)

### Authentication model for downstream services

**Only `auth-service` validates JWTs.** All other services trust two
HTTP headers that the API Gateway (Batch 9) will set:

- `X-User-Id` — UUID of the authenticated user
- `X-User-Role` — `SUPER_ADMIN`, `ADMIN`, or `VOTER`

In development, any client can forge these headers. Downstream services
must not be exposed to the public internet before Batch 9 deploys the
gateway with header-stripping.

Sample call:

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
- **DTO suffixes** — `Request` for inbound, `Response` for outbound.
- **REST paths** — plural nouns, kebab-case for multi-word segments.
- **Kafka topics** — lowercase, dot-separated, `<domain>.<event>`.
- **Service interfaces** in `service/`, implementations in `service/impl/`
  with an `Impl` suffix.
- **Flyway owns the schema.** Hibernate runs with `ddl-auto: validate`.
- **Swagger** is enabled only in the `dev` profile.
- **Secrets** — environment variables locally, Kubernetes Secrets in
  deployment.
- **The parent POM's compiler plugin must not declare
  `<annotationProcessorPaths>`.**
- **Test files must end in `Test`, not `IT`.**
- **Testcontainers for integration tests.**
- **Use `MockMvc` for HTTP-layer tests, not `TestRestTemplate`.**
- **Use `MockWebServer` for testing `WebClient` clients.**
- **Every service that injects `SecureRandom` or `Clock` must declare
  the corresponding `@Bean`.**
- **`@ConfigurationPropertiesScan` is required** for `@ConfigurationProperties`
  records to bind.
- **`@ExceptionHandler` must be unique per exception type across
  `@ControllerAdvice` classes.**
- **Every `GlobalExceptionHandler` with `@ExceptionHandler(Exception.class)`
  must have an explicit `@ExceptionHandler(ResponseStatusException.class)`.**
- **Lazy JPA associations need `JOIN FETCH` when mapped to DTOs outside
  a transaction.**
- **Cross-service references use UUIDs, not foreign keys.**
- **Downstream services trust `X-User-*` headers set by the gateway.**
- **Cross-service clients fail closed.**
- **Kafka producer serializer must be `StringSerializer`** when the
  payload is already JSON-serialized by the application.
- **Kafka Testcontainers must use `org.testcontainers.kafka.KafkaContainer`
  with `apache/kafka:3.8.0`.** Do NOT use the deprecated
  `org.testcontainers.containers.KafkaContainer` class — it only supports
  Confluent 7.4 and earlier, and hangs on Confluent 7.5+ (which defaults
  to KRaft mode).
- **Only test classes that need Kafka should start a Kafka container.**
  Each consumes ~1 GB. In `ballot-service`, only `OutboxPublisherTest`
  needs Kafka; in `tally-service`, only `EndToEndVotePipelineTest`. The
  others set `spring.kafka.bootstrap-servers=localhost:9092` with a
  `poll-interval-ms` high enough to disable scheduling.
- **When a `@Scheduled` method is present, disable it in tests** that
  write the same rows it might process. Use
  `app.outbox.poll-interval-ms=999999999` in
  `@SpringBootTest(properties = {...})`.
- **The `votes` table must never have a plaintext `candidate_id` column.**
  Vote choice is stored only as `encrypted_choice`.

## Security posture

- Access tokens are short-lived (default 15 minutes); refresh tokens rotate.
- JWT signing uses HS256. RS256 migration comes in Batch 9.
- Refresh tokens are **hashed** in Redis (SHA-256).
- OTPs are **hashed** in Redis (SHA-256), 5-minute TTL, 5-attempt limit.
- Passwords are BCrypt cost factor 12.
- One active session per user.
- Biometric authentication is challenge-response, hardware-backed. **Not
  yet implemented.**
- `vote.cast` events carry an opaque `ballotToken`, never a `voterId`.
- Notification and Audit services will not subscribe to `vote.cast` or
  `tally.updated` (enforced by future architecture test).
- Aggregated results are public; individual ballots are never exposed.
- `/identity/verify` requires `X-Service-Token`.
- **Downstream services do not validate JWTs.** They trust `X-User-Id` /
  `X-User-Role` headers.
- **`candidate-service` verifies admin scope via auth-service.**
  **`voter-service` verifies AIN via identity-service.** Both fail closed.
- **Facial verification is not implemented.**
- **Vote unlinkability is enforced at the schema level.**
- **Vote choice is encrypted at rest (AES-256-GCM).**
- **One-vote-per-office is enforced by a database unique constraint.**
- **Votes are not silently lost between DB commit and Kafka publish**
  (transactional outbox pattern).
- **The AES key is shared between ballot-service and tally-service (D18=A).**
  This is the single point of trust for vote confidentiality. A compromise
  of either service reveals all votes. The correct production design is a
  KMS or hybrid RSA-OAEP + AES. This is a documented limitation.
- **The hash chain is tamper-evident, not tamper-proof.** Any modification
  to an earlier entry is detectable by an external verifier walking the
  exported chain. It does not prevent an operator from rewriting the
  entire chain. External checkpoints (signed exports, published hashes)
  are needed for that. Documented as a limitation.
- **Dead-letter handling is not implemented.** A `vote.cast` event that
  fails to decrypt repeatedly will be retried indefinitely. A DLQ topic
  is a future addition.

Full threat model: `docs/security-threat-model.md` (added in Batch 11).

## Documentation

- `docs/requirements-traceability.md` (planned)
- `docs/architecture-overview.md` (planned)
- `docs/architecture-decisions.md` (planned)
- `docs/security-threat-model.md` (planned)
- `docs/voting-integrity-limitations.md` (planned)
- `docs/batch4-summary.md`
- `docs/batch5-summary.md`
- `docs/batch6-summary.md`
- `docs/batch7-summary.md`

## Contributing

This is a personal project. There is no external contribution process.

## License

Not yet decided. Until a license file is added, all rights are reserved.
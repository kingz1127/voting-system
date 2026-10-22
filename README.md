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
    │   ├── tally-service/             Vote aggregation and hash-chained tally
    │   ├── live-results-service/      WebSocket / REST live aggregate results
    │   ├── notification-service/      Event-driven email and SMS dispatch
    │   └── audit-service/             Append-only audit log
    ├── infrastructure/                Local Docker infrastructure
    │   ├── docker-compose.yml         Postgres, Redis, Kafka
    │   └── postgres-init/             One-time DB provisioning SQL
    ├── docs/                          Design, security, operational docs
    │   ├── batch4-summary.md
    │   ├── batch5-summary.md
    │   ├── batch6-summary.md
    │   ├── batch7-summary.md
    │   └── batch8-summary.md
    ├── .env.example                   Environment variable template
    ├── .gitignore
    └── README.md

The React Native client (`voting-app/`) is added in a later phase.
The API Gateway is added in Batch 9. Docker and Kubernetes deployment are
added in Batch 10.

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
| `tally-service` | Vote aggregation and hash-chained tally | Complete (Batch 7.5) | 28 |
| `live-results-service` | Real-time aggregate results (WebSocket + REST) | Complete (Batch 8.1) | 4 |
| `notification-service` | Event-driven email and SMS dispatch | Complete (Batch 8.2) | 5 |
| `audit-service` | Append-only audit log | Complete (Batch 8.3) | 6 |
| `api-gateway` | Single entry point and routing | Not started (Batch 9) | — |

Total across the reactor as of Batch 8.4: **329 tests, all passing.**

## Prerequisites

- **JDK 17** — required by the parent POM's `<release>` element.
- **Maven 3.9+** — verify with `mvn -version`.
- **Docker Desktop** — required for local PostgreSQL, Redis, Kafka, and for
  all Testcontainers integration tests.

### Windows note

If your shell's default `java` is a different JDK from the one Maven uses,
verify both:

    java -version
    mvn -version

The version reported by `mvn -version` is the one Maven compiles with.

### Docker memory

The full reactor now includes **five Kafka Testcontainers** (ballot, tally,
live-results, notification, audit) plus Postgres for ten services plus
Redis for three services. Docker Desktop's default memory (3.77 GiB) is
not enough. Allocate at least **8 GiB** to Docker Desktop
(**Settings → Resources → Advanced → Memory**).

If the full reactor fails with `Container startup failed`, increase Docker
memory or run the failing module alone. Do not run `mvn test` in two
terminals simultaneously.

### Port 5432 conflict with local PostgreSQL

If a local PostgreSQL installation is running on port 5432, it will
conflict with the Docker Postgres container. Stop the local service before
starting Docker:

    # Windows (as Administrator)
    net stop postgresql-x64-18

Verify with `netstat -ano | findstr :5432` — one LISTENING entry only.

## Building and testing

From `backend/`:

    mvn -q -DskipTests clean install
    mvn test

Expected at end of Batch 8.4 (with Docker running, 8 GiB allocated):

    votingapp-common        Tests run: 16
    identity-service        Tests run: 24
    auth-service            Tests run: 100
    election-service        Tests run: 38
    candidate-service       Tests run: 29
    voter-service           Tests run: 45
    ballot-service          Tests run: 34
    tally-service           Tests run: 28
    live-results-service    Tests run: 4
    notification-service    Tests run: 5
    audit-service           Tests run: 6
    Total                   329 tests, all passing

The full reactor takes 20–40 minutes depending on machine speed.

## Local infrastructure

PostgreSQL, Redis, and Kafka run in Docker containers defined in
`infrastructure/docker-compose.yml`.

### Start infrastructure

    cd infrastructure
    docker compose up -d
    docker compose ps

Expected: `voting-postgres`, `voting-redis`, `voting-kafka` all
`Up ... (healthy)`.

### Databases

The `postgres-init/01-create-databases.sql` script provisions these
databases on first container creation:

`identity`, `auth`, `election`, `candidate`, `voter`, `ballot`, `tally`,
`notification`, `audit`.

To reset everything:

    docker compose down -v
    docker compose up -d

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
    docker exec -it voting-postgres psql -U voting -d notification
    docker exec -it voting-postgres psql -U voting -d audit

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
| live-results-service | 8089 | `/actuator/health` | (no Swagger — WebSocket) |
| notification-service | 8090 | `/actuator/health` | `/swagger-ui/index.html` |
| audit-service | 8091 | `/actuator/health` | `/swagger-ui/index.html` |

### Endpoints

#### identity-service (8082)
- `POST /identity/register` (public) — issue an App Identity Number
- `POST /identity/verify` (internal, requires `X-Service-Token`)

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

#### live-results-service (8089)
- `WS /ws` — STOMP over SockJS
- Subscribe to `/topic/live-results/{electionCycleId}/{officeId}`
- `GET /live-results/{electionCycleId}/{officeId}/snapshot` (public)

#### notification-service (8090)
- No public REST endpoints. Purely event-driven.
- `GET /actuator/health` only.

#### audit-service (8091)
- `GET /audit?actionType=&actorId=&page=&size=` (SUPER_ADMIN only)

### Authentication model for downstream services

**Only `auth-service` validates JWTs.** All other services trust two
HTTP headers that the API Gateway (Batch 9) will set:

- `X-User-Id` — UUID of the authenticated user
- `X-User-Role` — `SUPER_ADMIN`, `ADMIN`, or `VOTER`

**In development, any client can forge these headers.** Downstream services
must not be exposed to the public internet before Batch 9 deploys the
gateway with header-stripping.

Sample call:

    curl -X POST http://localhost:8084/elections \
      -H "Content-Type: application/json" \
      -H "X-User-Id: 00000000-0000-0000-0000-000000000001" \
      -H "X-User-Role: SUPER_ADMIN" \
      -d '{"year":2027,"startDateTime":"2027-06-01T00:00:00Z","endDateTime":"2027-06-15T00:00:00Z"}'

## Security invariants enforced by tests

The following rules are enforced by passing tests. Breaking any of them
fails the build.

**1. Vote unlinkability (Batch 6.4).** `VoterUnlinkabilityTest` in
ballot-service verifies:
- `votes` has no `voter_id`, `user_id`, `app_identity_number`, `device_id`,
  `ip_address`, or `session_id` column.
- `voter_ballot_status` has no `ballot_token`, `vote_id`, `encrypted_choice`,
  or `candidate_id` column.
- No foreign key links the two tables.

**2. Vote confidentiality (Batch 6.6).** `VoterUnlinkabilityTest` also
verifies that `votes.candidate_id` does not exist. The vote choice is
stored only as `encrypted_choice` (AES-256-GCM).

**3. One-vote-per-office (Batch 6.4).** `VoteCastingConcurrencyTest` fires
100 concurrent inserts against `voter_ballot_status` and verifies exactly
one succeeds.

**4. Tally idempotency under concurrency (Batch 8.3, fixed).**
`TallyIdempotencyUnderConcurrencyTest` fires 10 concurrent threads at the
same `vote.cast` event and verifies exactly one counts. The fix uses
PostgreSQL `INSERT ... ON CONFLICT DO NOTHING`.

**5. Vote.cast payload has no voter identity (Batch 1).**
`VoteCastEventTest` in `votingapp-common` fails the build if any of these
fields are added to `VoteCastEvent`: `voterId`, `deviceId`,
`appIdentityNumber`, `userId`, `ipAddress`, `voterEmail`.

**6. Notification and Audit must not consume vote data (Batch 8.2, 8.3).**
`TopicSubscriptionTest` in notification-service and audit-service scans
every `@KafkaListener` on the classpath and fails the build if any subscribes
to `vote.cast` or `tally.updated`.

**7. Hash chain tamper detection (Batch 7.4).** `HashChainEndToEndTest` and
`HashChainServiceImplTest` verify that any modification to an earlier tally
entry is detected by the chain verifier.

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
- **`@ConfigurationPropertiesScan` is required** on the application class.
- **`@ExceptionHandler` must be unique per exception type across
  `@ControllerAdvice` classes.**
- **Every `GlobalExceptionHandler` with `@ExceptionHandler(Exception.class)`
  must have an explicit `@ExceptionHandler(ResponseStatusException.class)`.**
- **Lazy JPA associations need `JOIN FETCH` when mapped to DTOs outside
  a transaction.**
- **Cross-service references use UUIDs, not foreign keys.**
- **Downstream services trust `X-User-*` headers set by the gateway.**
- **Cross-service clients fail closed.**
- **Kafka producer serializer must be `StringSerializer`** when the payload
  is already JSON-serialized by the application.
- **Kafka consumer's `auto-offset-reset` should be `earliest`** when the
  service can safely replay (idempotent processing). Use `latest` only for
  services that cannot tolerate replay.
- **Kafka Testcontainers must use `org.testcontainers.kafka.KafkaContainer`
  with `apache/kafka:3.8.0`.** Do NOT use the deprecated
  `org.testcontainers.containers.KafkaContainer`.
- **KafkaTemplate must be injected as `KafkaTemplate<?, ?>`** (wildcard) with
  a cast inside the method, or as a raw `KafkaTemplate` in tests. Do not
  inject a specific generic type.
- **Every Kafka producer or consumer configuration must explicitly declare
  the serializers.** Do not rely on Spring Boot defaults.
- **Only test classes that need Kafka should start a Kafka container.**
- **When a `@Scheduled` method is present, disable it in tests** with a high
  `poll-interval-ms` in `@SpringBootTest(properties = {...})`.
- **The `votes` table must never have a plaintext `candidate_id` column.**
- **Shared event classes must be created in `votingapp-common` and the shared
  module must be rebuilt (`mvn -pl votingapp-common clean install`) before
  any consuming service is compiled.**

## What is not in this project (documented limitations)

- **No API Gateway yet.** Downstream services trust headers that any client
  can forge. Batch 9 deploys the gateway with JWT validation and header
  stripping.
- **No per-ADMIN scope enforcement at the application level.** Deferred to
  Batch 9 where the gateway can inject scope into requests.
- **Facial verification is not implemented.** `identity-service` returns
  `MANUAL_REVIEW` for every name-matching identity check; a human compares
  selfies manually.
- **Biometric authentication is not implemented.** Device biometrics are a
  documented challenge-response design, deferred.
- **The AES key is shared between ballot-service and tally-service.** This
  is the single point of trust for vote confidentiality. A KMS or hybrid
  RSA-OAEP + AES design is the correct production answer.
- **The hash chain is tamper-evident, not tamper-proof.** External checkpoints
  are needed to detect a full-chain rewrite.
- **Dead-letter handling is not implemented.** A `vote.cast` event that fails
  to decrypt repeatedly is retried indefinitely.
- **`candidate_id` is not stored in `votes`.** The tally service must decrypt
  `encrypted_choice` to count. This requires the AES key in tally-service.
- **The React Native client is not yet implemented.**

## Documentation

- `docs/requirements-traceability.md` (planned for Batch 11)
- `docs/architecture-overview.md` (planned for Batch 11)
- `docs/architecture-decisions.md` (planned for Batch 11)
- `docs/security-threat-model.md` (planned for Batch 11)
- `docs/voting-integrity-limitations.md` (planned for Batch 11)
- `docs/batch4-summary.md`
- `docs/batch5-summary.md`
- `docs/batch6-summary.md`
- `docs/batch7-summary.md`
- `docs/batch8-summary.md`

## Contributing

This is a personal project. There is no external contribution process.

## License

Not yet decided. Until a license file is added, all rights are reserved.
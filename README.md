# Nigerian Political Voting System

A personal, educational microservices voting platform that models Nigerian election structures: Presidential, Governor, Senate, House of Representatives, Chairman, and Councillor.

## Status — read this first

- This is **NOT** an official Nigerian election system.
- This is **NOT** affiliated with INEC.
- This is **NOT** connected to NIMC.
- This is **NOT** suitable for legally binding public elections.
- The "App Identity Number" issued by this system is **not** a Nigerian National Identification Number. It is issued entirely within this application and has no legal standing.

This project is a personal / portfolio / learning exercise. Any real use should be limited to simulations, non-official association elections (student unions, cooperatives, clubs), and educational demonstrations. It has not been independently security-audited. See [`docs/voting-integrity-limitations.md`](docs/voting-integrity-limitations.md).

## Project state

| Batch | Scope | Status |
|---|---|---|
| 1 | Shared module (`votingapp-common`) | ✅ Complete |
| 4 | Election + candidate services | ✅ Complete |
| 5 | Voter service | ✅ Complete |
| 6 | Ballot service | ✅ Complete |
| 7 | Tally service | ✅ Complete |
| 8 | Live results + notification + audit | ✅ Complete |
| 9 | API Gateway | ✅ Complete |
| 10.1 | Dockerfiles for all 12 modules + base compose file | ✅ Complete |
| 10.2 | Foundational services (identity, auth, election, candidate) | ✅ Complete — verified |
| 10.3 | Voting flow services (voter, ballot, tally, live-results) | ✅ Complete — verified |
| 10.4 | Dispatch + audit + gateway; full 14-container stack | ✅ Complete — verified |
| 10.5 | Kubernetes manifests | 🟡 Written, **not verified** (see [Kubernetes](#kubernetes)) |
| 11 | Final documentation | ✅ Documentation set written; runtime and implementation verification remain separate |

All 14 containers ran healthy and all 11 backend services answered `UP` on `/actuator/health` in the local Docker Compose stack. Docker Compose is the supported local runtime.

Test counts in this README come from the project's batch summaries. They were not re-run for the documentation pass. See [`docs/testing-guide.md`](docs/testing-guide.md).

**Important:** Documentation being complete does not mean every feature is implemented, security-hardened, or independently verified. Deferred work and known limitations are listed below.

## Repository layout

```text
nigerian-voting-system/
├── backend/                       Spring Boot microservices (Java 17)
│   ├── pom.xml                    Parent POM (aggregator)
│   ├── .env                       Local environment (gitignored)
│   ├── docker-compose.yml         Full 14-container local stack
│   ├── docker-compose.override.yml  Local memory limits (see docs/docker-guide.md)
│   ├── Dockerfile.runtime         Runtime-only image build for unstable networks
│   ├── infrastructure/
│   │   └── docker/postgres/init/
│   │       └── 01-create-dbs.sql  Creates the 9 service databases
│   ├── k8s/                       Kubernetes manifests (unverified)
│   ├── k8s-fixed/                 Same services with longer startup probes and resource limits (unverified)
│   ├── votingapp-common/          Shared enums, DTOs, events, constants
│   ├── identity-service/          App Identity Number issuance, verification
│   ├── auth-service/              Login, JWT, OTP, sessions, recovery, Super Admin seeder
│   ├── election-service/          Election cycles, offices, parties
│   ├── candidate-service/         Candidate registration and approval
│   ├── voter-service/             Voter profiles, verification, turnout
│   ├── ballot-service/            Ballot generation and vote casting
│   ├── tally-service/             Vote aggregation and hash-chained tally
│   ├── live-results-service/      WebSocket / REST live aggregate results
│   ├── notification-service/      Event-driven email (Brevo) and SMS dispatch
│   ├── audit-service/             Append-only audit log
│   └── api-gateway/               Single entry point (Spring Cloud Gateway)
├── infrastructure/                Legacy, superseded by backend/docker-compose.yml
├── docs/                          Architecture, security, operations (see Documentation)
├── .env.example                   Environment variable template
├── .gitignore
└── README.md
```

The React Native client (`voting-app/`) does not exist yet.

## Backend modules

| Module | Purpose | Reported tests |
|---|---|---:|
| `votingapp-common` | Shared enums, DTOs, events, constants | 16 |
| `identity-service` | App Identity Number issuance, internal verification | 24 |
| `auth-service` | Login, JWT, OTP, session, recovery, admin assignments, Super Admin seeder | 100 |
| `election-service` | Election cycles, offices, parties | 38 |
| `candidate-service` | Candidate registration and approval | 29 |
| `voter-service` | Voter profiles, verification, turnout, districts | 45 |
| `ballot-service` | Ballot generation and vote casting | 34 |
| `tally-service` | Vote aggregation and hash-chained tally | 28 |
| `live-results-service` | Real-time aggregate results (WebSocket + REST) | 4 |
| `notification-service` | Event-driven email (Brevo) and SMS dispatch | 5 |
| `audit-service` | Append-only audit log | 6 |
| `api-gateway` | Single entry point and routing | Not reported |
| **Total (to Batch 8.4)** | | **329** |

These are previously reported counts, not a claim that all tests were re-run during the documentation update.

## Prerequisites

- **JDK 17.** `java -version` and `mvn -version` must both report 17.
- **Maven 3.9+.**
- **Docker Desktop.** Required for the stack and for Testcontainers tests.
- **Docker memory.**
  - Running the stack: about 2 GB was observed for all 14 containers, so a 4 GB Docker limit works.
  - Running the full test suite (`mvn test`): at least 8 GiB.
- **Brevo account** (optional) for real transactional email via SMTP. The free plan's limits and eligibility can change; check Brevo's current terms and account approval status.

### Windows notes

- Use `curl.exe`, not `curl`. In PowerShell, `curl` is an alias for `Invoke-WebRequest` and rejects `-X`, `-H` and `-d`. Put JSON bodies in a file and use `--data-binary "@file.json"`.
- Port 8085 may be taken by `ScpTrayApp.exe`, and 8080 by IIS or other dev servers. Check with `netstat -ano | findstr :<port>`. Use `docker exec` for health checks if the port is taken.
- A native PostgreSQL service on 5432 can intercept host connections. If you need to stop it, identify the correct service first and run the stop command in an Administrator terminal.
- On an 8 GB laptop, limit WSL2 so Windows keeps its share:

```powershell
Set-Content -Path "$env:USERPROFILE\.wslconfig" -Value "[wsl2]`nmemory=4GB`nprocessors=4`nswap=4GB" -Encoding ascii
wsl --shutdown
```

Restart Docker Desktop, then check `docker info --format "{{.MemTotal}}"` (about 4.1 billion bytes was observed).

## Local Docker stack

### What runs

`backend/docker-compose.yml` defines 14 containers on one network:

| Container | Service | Port | Role |
|---|---|---:|---|
| `votingapp-postgres` | postgres | 5432 | All 9 service databases |
| `votingapp-redis` | redis | 6379 | Sessions, rate limits, OTP |
| `votingapp-kafka` | kafka | 9092, 29092 | Event bus (KRaft, single node) |
| `votingapp-identity` | identity-service | 8082 | App Identity Numbers |
| `votingapp-auth` | auth-service | 8083 | Login, JWT, OTP, recovery |
| `votingapp-election` | election-service | 8084 | Election cycles, offices |
| `votingapp-candidate` | candidate-service | 8085 | Candidate approval |
| `votingapp-voter` | voter-service | 8086 | Voter profiles, verification |
| `votingapp-ballot` | ballot-service | 8087 | Vote casting, encryption |
| `votingapp-tally` | tally-service | 8088 | Counting, hash chain |
| `votingapp-live-results` | live-results-service | 8089 | WebSocket aggregate |
| `votingapp-notification` | notification-service | 8090 | Email/SMS dispatch |
| `votingapp-audit` | audit-service | 8091 | Append-only audit log |
| `votingapp-gateway` | api-gateway | 8080 | Single entry point |

### Start

From `backend/`:

```bash
docker compose up -d --no-build
```

`--no-build` uses the images you already have instead of rebuilding them. First startup takes 4 to 6 minutes because each service runs its Flyway migrations on an empty database.

On a 4 GB Docker limit, start in groups and check `docker stats --no-stream` between them:

```bash
docker compose up -d --no-build identity-service
docker compose up -d --no-build auth-service
docker compose up -d --no-build election-service candidate-service voter-service
docker compose up -d --no-build ballot-service tally-service
docker compose up -d --no-build notification-service audit-service
docker compose up -d --no-build live-results-service
docker compose up -d --no-build --no-deps api-gateway
```

The gateway waits for all eleven services unless you pass `--no-deps`.

### Verify

```bash
docker compose ps        # expect 14 containers, all healthy
```

PowerShell, all ports at once:

```powershell
8080,8082,8083,8084,8085,8086,8087,8088,8089,8090,8091 | ForEach-Object { "$_ -> " + (curl.exe -s "http://localhost:$_/actuator/health") }
```

Each should return `{"status":"UP",...}`. "Healthy" means the Actuator endpoint answers. It does not prove business logic works.

### Stop

```bash
docker compose down          # stop containers, keep data
docker compose down -v       # stop containers and DELETE all data
```

**`down -v`, `docker system prune -a` and a Docker Desktop factory reset can destroy data or images.** Back up first using [`docs/backup-and-restore.md`](docs/backup-and-restore.md).

### Build images

The service Dockerfiles are multi-stage and download Maven dependencies inside Docker. On an unstable network they may fail partway and discard what they downloaded. The reliable route:

```powershell
mvn -B -Dmaven.test.skip=true package
docker build -f Dockerfile.runtime --build-arg SERVICE=ballot-service -t voting/ballot-service:dev .
docker compose up -d --no-build --force-recreate ballot-service
```

`Dockerfile.runtime` and the loop that builds all images are in [`docs/docker-guide.md`](docs/docker-guide.md). Build images one at a time. Parallel Maven builds may be OOM-killed. Tests are skipped in this path, so run them separately.

### Environment variables

`backend/.env` (gitignored) is read by `docker-compose.yml` and passed to every container. It has five groups:

1. Infrastructure connection details: `POSTGRES_*`, `REDIS_*`, `KAFKA_*`
2. Per-service ports and database URLs: `IDENTITY_PORT`, `IDENTITY_DB_URL`, and so on
3. Service-to-service URLs
4. Shared secrets: `JWT_SIGNING_KEY`, `BALLOT_AES_KEY`, `TALLY_AES_KEY`
5. Email credentials: `BREVO_SMTP_USERNAME`, `BREVO_SMTP_PASSWORD`

**`BALLOT_AES_KEY` and `TALLY_AES_KEY` must be byte-identical.** Ballot encrypts with one and tally decrypts with the other. If they differ, votes fail to decrypt. Generate fresh values for anything shared:

```bash
openssl rand -base64 32
```

Never commit `.env`, and never paste its values into chats or tickets. Every container currently receives every variable, and every service connects to Postgres as the `postgres` superuser. See [`docs/environment-configuration.md`](docs/environment-configuration.md).

## Email via Brevo (`notification-service`)

The notification service is designed to send transactional email through Brevo SMTP. Setup instructions are documented in [`docs/brevo-setup.md`](docs/brevo-setup.md).

**Implementation status:** the following describes the planned or reported Scope B integration. Verify the current source code, build, health endpoint, and a real test email before treating any item as operationally verified.

- Real SMTP delivery through `SmtpEmailProvider`.
- Kafka-level retries using `ExponentialBackOffWithMaxRetries`, with a dead-letter topic.
- An `/actuator/health` component named `emailProvider` for SMTP connectivity.
- HTML and plaintext templates for five notification types.

### Prerequisites

1. A Brevo account with a verified sender address.
2. The following variables configured in `backend/.env`:
  - `BREVO_SMTP_USERNAME`
  - `BREVO_SMTP_PASSWORD`
  - `EMAIL_FROM`
  - `EMAIL_FROM_NAME`
3. Leave `EMAIL_PROVIDER` unset if the application defaults to `smtp`. Do not set it to `logging` when real email delivery is expected.

### Verify the setup

```bash
curl -s http://localhost:8090/actuator/health | jq '.components.emailProvider'
```

Expect the component status to be `UP`, provided the health indicator is configured and its SMTP connectivity check succeeds.

If `emailProvider` is `DOWN`, see [`docs/brevo-setup.md`](docs/brevo-setup.md), under **Troubleshooting**.

SMTP acceptance does not guarantee inbox delivery. Verify actual delivery separately through the recipient inbox or Brevo message activity. Do not treat a successful health check alone as proof that a particular email reached its recipient.

### Deferred email work — Scope C

- Automatic OTP reissue following email delivery failure.
- Brevo delivery webhooks; `DELIVERED` and `BOUNCED` statuses are not populated by the SMTP integration alone.
- Transactional outbox implementation in the calling services.
- Moving OTPs out of Kafka event payloads and into a safer reference-based notification flow.

**Privacy warning:** OTPs are carried in `NotificationRequestedEvent.templateData` through Kafka before they reach the email provider, and the broker may retain them. See [`docs/event-contracts.md`](docs/event-contracts.md). This is a known security limitation, not a recommended production design.

## Super Admin onboarding

On first start, auth-service seeds a Super Admin if none exists. Without it, nobody could approve candidates, assign admins or read the audit log.

- Username: `superadmin`.
- Password: random, 12 characters.
- Role: `SUPER_ADMIN`.
- Status: `ACTIVE`.
- The seeder is idempotent. If a Super Admin exists, it does nothing.

### Find the password

```powershell
docker compose logs auth-service | findstr "SUPER ADMIN"
```

On Linux or macOS use `grep "SUPER ADMIN"`. Expected:

```text
*** SUPER ADMIN CREATED ***
*** Username: superadmin
*** Password: <random-string>
*** Change this password immediately after login! ***
```

Copy it immediately. It is printed to the logs and is not recoverable through the application.

### Log in

Linux or macOS:

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"superadmin","password":"<random-string>"}'
```

PowerShell:

```powershell
Set-Content -Path login.json -Encoding ascii -Value '{"username":"superadmin","password":"<random-string>"}'
curl.exe -X POST http://localhost:8080/auth/login -H "Content-Type: application/json" --data-binary "@login.json"
```

The response includes an `accessToken`. Send it as `Authorization: Bearer <token>`. Delete `login.json` afterwards.

### If you lose the password

Inspect the actual schema and table name first. Do not blindly delete an account on a shared or important database. For a disposable local demo database, the following commands illustrate the recovery approach:

```bash
docker exec votingapp-postgres psql -U postgres -d auth -c "\dt"
docker exec votingapp-postgres psql -U postgres -d auth -c "DELETE FROM user_account WHERE role = 'SUPER_ADMIN';"
docker compose restart auth-service
```

**Limitation:** Printing a password to the log is acceptable only for a personal demo, not a shared deployment. Read initial credentials from a secret store and force a change on first login in any shared deployment. Restrict and clean up logs after copying credentials. Confirm the table and column names before running a destructive SQL statement.

## Public API paths

The gateway (`:8080`) routes bare path prefixes. **There is no `/api/v1` prefix.**

| Prefix | Service |
|---|---|
| `/identity` | identity-service |
| `/auth`, `/admin` | auth-service |
| `/elections`, `/offices`, `/parties` | election-service |
| `/candidates` | candidate-service |
| `/voters` | voter-service |
| `/ballot`, `/votes` | ballot-service |
| `/tally` | tally-service |
| `/live-results` | live-results-service |
| `/notifications` | notification-service |
| `/audit` | audit-service |

Gateway rate limits (defaults): 60 requests/minute per IP for anonymous callers, 120 per user when authenticated, 10 per IP for login. Confirm the active configuration before relying on these values.

### Endpoints

**`identity-service` (8082):** `POST /identity/register` (public). `POST /identity/verify` (internal, requires `X-Service-Token`).

**`auth-service` (8083):** `POST /auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/otp/verify`. `POST /auth/recovery/start`, `/confirm-otp`, `/confirm-biometric`, `/complete`. `POST /admin/assignments`, `GET /admin/assignments/{adminId}`, `DELETE /admin/assignments/{id}`. `GET /admin/assignments/{adminId}/has-scope` (internal).

**`election-service` (8084):** `POST /elections`, `GET /elections`, `GET /elections/{id}`, `POST /elections/{id}/force-close`. `POST /offices`, `GET /offices?electionCycleId=...` or `?jurisdictionLevel=...&jurisdictionValue=...`. `POST /parties`, `GET /parties`.

**`candidate-service` (8085):** `POST /candidates` (ADMIN, scope verified through auth-service). `GET /candidates?officeId=...`. `POST /candidates/{id}/approve` (SUPER_ADMIN). `POST /candidates/{id}/reject` (SUPER_ADMIN, reason required).

**`voter-service` (8086):** `GET /voters/me` (VOTER). `GET /voters/pending-review` (ADMIN or SUPER_ADMIN). `POST /voters/{id}/decision` (ADMIN or SUPER_ADMIN, reason required for REJECT). `GET /voters/stats?state=&lga=` (any authenticated user).

**`ballot-service` (8087):** `GET /ballot/me?electionCycleId=...` (VOTER). `POST /votes` (VOTER).

**`tally-service` (8088):** `GET /tally/{officeId}?electionCycleId=...` and `GET /tally/{officeId}/export?electionCycleId=...` (any authenticated user).

**`live-results-service` (8089):** `WS /ws` (STOMP over SockJS), subscribe to `/topic/live-results/{electionCycleId}/{officeId}`. `GET /live-results/{electionCycleId}/{officeId}/snapshot` (public). The gateway has no `/ws` route, so connect to port 8089 directly until that is added.

**`notification-service` (8090):** no public endpoints. Event-driven.

**`audit-service` (8091):** `GET /audit?actionType=&actorId=&page=&size=` (SUPER_ADMIN only).

A fuller inventory is available in [`docs/api-reference.md`](docs/api-reference.md).

### First registration

```powershell
Set-Content -Path register.json -Encoding ascii -Value '{"fullName":"Test Voter","email":"test.voter@example.com","dateOfBirth":"1990-05-14","stateOfOrigin":"LAGOS","stateOfResidence":"LAGOS","lgaOfOrigin":"IKEJA","selfieRef":"demo-selfie-001"}'
curl.exe -i -X POST http://localhost:8080/identity/register -H "Content-Type: application/json" --data-binary "@register.json"
```

Use synthetic people only. An empty body returns `400` listing the required fields. Confirm enum spelling and the exact age rule against the current implementation before relying on them.

## OTP resend — design addendum (deferred; not implemented by this documentation)

This section records a proposed endpoint for resending one-time passwords. **It is a design specification, not a claim that the route exists or is wired into the frontend.** Keep it separate from the Brevo SMTP integration work until it is implemented and tested.

### Proposed endpoint

`POST /auth/otp/resend`

Proposed request:

```json
{
  "userId": "user-uuid",
  "purpose": "EMAIL_VERIFICATION"
}
```

The exact identifier and purpose enum must match the existing auth-service domain model. Do not introduce a new enum or accept arbitrary purpose strings without checking the current implementation.

### Proposed response

Return a generic `202 Accepted` response, such as:

```json
{
  "message": "If the request is eligible, a new verification code will be sent."
}
```

The response should not reveal whether a user exists, whether an OTP is active, whether an email address is registered, or whether the account is eligible for a resend. Return a generic response for eligible and ineligible requests wherever practical.

### Required behaviour

1. Validate the request and supported OTP purpose.
2. Apply a server-side cooldown of **at least 60 seconds per `(userId, purpose)`**. This is a starting design value, not a substitute for broader abuse controls.
3. Apply additional rate limits by IP and account or other suitable identifier to limit automated abuse.
4. Check the account's state and whether that OTP purpose is valid for the current workflow.
5. Issue or resend the OTP using the existing auth-service OTP issuance flow.
6. Publish the notification request only after the OTP operation has passed validation and rate limiting.
7. Return the generic response without exposing the OTP, account status, or notification-provider result.
8. Record an audit/security event that excludes the OTP and other secrets.
9. Ensure a resend cannot reset or bypass the existing verification-attempt limit, account lockout, expiry rules, or other anti-brute-force protections.
10. Ensure notification publication failures are handled explicitly; do not claim that an email was sent merely because a request was accepted.

### Important implementation checks

Before implementation, inspect the existing `issueOtp` flow and determine whether it resets the verification-attempt counter. Resending must not become a way to bypass verification protections. Confirm how OTP expiry, invalidation, concurrent resends, Redis cooldowns, and Kafka publication failures are currently handled.

The current event design may place OTP values in `NotificationRequestedEvent.templateData`. The resend endpoint does not solve that underlying risk. A later security improvement should pass a notification reference rather than the raw OTP through Kafka, or use another design that avoids retaining OTP secrets in broker messages.

### Implementation scope

The implementation will likely involve:

- An auth-service controller endpoint and request/response DTOs.
- A resend service method that reuses the existing OTP issuance logic safely.
- Redis-backed cooldown and rate-limit handling.
- OTP purpose, expiry, and verification-attempt checks.
- Notification event publication and failure handling.
- Audit/security event handling.
- Unit and integration tests for eligibility, rate limiting, cooldowns, generic responses, expired codes, repeated requests, and publication failures.
- API documentation and a client-side resend control with a visible cooldown.

These are anticipated areas to inspect, not a definitive file list. Confirm the actual package names, classes, and existing patterns before modifying the repository.

### Acceptance criteria

- A valid eligible request can trigger the existing OTP delivery flow.
- Repeated requests during the cooldown do not issue unlimited OTPs.
- Account and IP rate limits are enforced server-side.
- Responses do not disclose whether an account exists or is eligible.
- Resending cannot reset or bypass verification-attempt protections.
- Expired or invalid OTP purposes are handled consistently with the existing workflow.
- Kafka or email-provider failures do not produce a false claim of successful delivery.
- Tests cover successful requests, cooldowns, rate limits, ineligible requests, concurrency, and failure cases.
- The endpoint is documented in Swagger/OpenAPI only after it exists in the application.
- The frontend is not considered integrated until it calls the implemented route and handles the response and cooldown correctly.

**Status:** Deferred. Do not add `POST /auth/otp/resend` to the list of implemented endpoints until the code, tests, and API documentation have been updated.

## Swagger

Per-service Swagger UI (dev profile only): `http://localhost:<port>/swagger-ui/index.html`.

An aggregated UI is documented at the gateway: `http://localhost:8080/webjars/swagger-ui/index.html`. If `/swagger-ui/index.html` gives 404, try the `/webjars/` path.

For a service's docs to load:

1. The service must be running.
2. It must run with the `dev` profile, because Swagger is off in the default profile. In Compose, setting `SPRING_PROFILES_ACTIVE=docker,dev` in `.env` may enable it, but this must be verified end to end.
3. The service's security filter must allow `/v3/api-docs` and `/swagger-ui/**` without authentication. Audit-service already does this. Add the same early return to any service whose docs show "Unauthorized", after reviewing its security configuration.

**Known issue:** during the documentation review, identity-service's `/v3/api-docs` returned HTTP 500 under the `docker` profile. The cause was not diagnosed. Never enable Swagger in a production deployment.

See [`docs/swagger-openapi-guide.md`](docs/swagger-openapi-guide.md).

## Authentication model

Only auth-service validates JWTs. Every other service trusts two headers set by the gateway:

- `X-User-Id`: UUID of the authenticated user
- `X-User-Role`: `SUPER_ADMIN`, `ADMIN` or `VOTER`

The gateway strips these headers from inbound requests, then sets them from the validated token. In production, only the gateway port should be published.

**In local development every service port is published**, so anyone who can reach those ports can forge the headers and bypass the gateway, including the admin scope checks. Do not expose the development stack to the internet or an untrusted network.

Dev-only call that bypasses the gateway:

```bash
curl -X POST http://localhost:8084/elections \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 00000000-0000-0000-0000-000000000001" \
  -H "X-User-Role: SUPER_ADMIN" \
  -d '{"year":2027,"startDateTime":"2027-06-01T00:00:00Z","endDateTime":"2027-06-15T00:00:00Z"}'
```

Normal call through the gateway:

```bash
curl -X POST http://localhost:8080/elections \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <jwt>" \
  -d '{"year":2027,"startDateTime":"2027-06-01T00:00:00Z","endDateTime":"2027-06-15T00:00:00Z"}'
```

## Running services without Docker

Each service has a `dev` profile that enables Swagger UI and DEBUG logging. Start only the infrastructure in Docker, then run the service you want:

```bash
docker compose up -d --no-build postgres redis kafka
docker compose stop identity-service auth-service election-service candidate-service voter-service ballot-service tally-service live-results-service notification-service audit-service api-gateway
mvn -pl <service-name> spring-boot:run -Dspring-boot.run.profiles=dev
```

Environment variables needed outside Docker:

| Variable | Value | Why |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | Enables Swagger and DEBUG logging |
| `JWT_SIGNING_KEY` | From `.env` | Must match auth-service and the gateway |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:29092` | The Docker name `kafka:9092` does not resolve from the host. Use the advertised host listener |
| `REDIS_HOST` | `localhost` | The Docker name `redis` does not resolve from the host |
| `REDIS_PORT` | `6379` | Explicit |
| `BALLOT_AES_KEY` | From `.env` | ballot-service only, must match tally |
| `TALLY_AES_KEY` | From `.env` | tally-service only, must match ballot |

Datasource URLs default to `localhost:5432`, so Postgres needs no override.

## Building and testing

From `backend/`:

```bash
mvn -q -DskipTests clean install
mvn test
```

Reported at the end of Batch 8.4 (Docker running, at least 8 GiB allocated): 329 tests passing. The full reactor takes 20 to 40 minutes. Stop the Compose stack first, and do not run `mvn test` from two terminals at once. Testcontainers may exhaust Docker memory.

For one module:

```bash
mvn -pl identity-service -am test
```

Test counts in this README are historical project reports. Re-run the relevant build and tests before claiming a change has passed verification.

## Security invariants enforced by tests

The following rules are covered by previously reported passing tests. Breaking one should fail the build if the corresponding tests are included and run.

1. **Vote unlinkability (schema).** `VoterUnlinkabilityTest` checks that `votes` has no `voter_id`, `user_id`, `app_identity_number`, `device_id`, `ip_address` or `session_id`; that `voter_ballot_status` has no `ballot_token`, `vote_id`, `encrypted_choice` or `candidate_id`; and that no foreign key links the two tables. It checks column names and keys only.
2. **Vote confidentiality.** `votes.candidate_id` does not exist. The choice is stored only as `encrypted_choice` (AES-256-GCM).
3. **One vote per office.** `VoteCastingConcurrencyTest` fires 100 concurrent inserts against `voter_ballot_status` and expects exactly one success.
4. **Tally idempotency.** `TallyIdempotencyUnderConcurrencyTest` runs 10 threads on the same `vote.cast` event and expects exactly one count.
5. **`vote.cast` has no voter identity.** `VoteCastEventTest` fails if `voterId`, `deviceId`, `appIdentityNumber`, `userId`, `ipAddress` or `voterEmail` is added.
6. **Notification and audit never read vote data.** `TopicSubscriptionTest` fails if either subscribes to `vote.cast` or `tally.updated`. It checks code, not broker permissions.
7. **Hash-chain tamper detection.** `HashChainEndToEndTest` and `HashChainServiceImplTest` detect an edit to an earlier tally entry.

Passing these tests does not establish overall election security, anonymity, legal compliance, or readiness for real voters.

## Kubernetes

Manifests exist in `backend/k8s` (namespace, ConfigMap, Secret, Postgres, Redis, Kafka, services, ingress) and `backend/k8s-fixed` (services with longer startup probes, timeouts and resource limits, starting at 0 replicas). **They are not verified.**

- The first attempt crash-looped. Services were killed by liveness probes while still starting on a resource-limited laptop. A longer startup probe fixed the probe problem, but a later crash (exit code 1) was never diagnosed because `kubectl logs` was blocked on the cluster that was used.
- The ConfigMap may not carry every variable that Compose passes, such as the per-service database URLs and `JWT_SIGNING_KEY`. This is a suspicion, not a confirmed cause.
- Use Docker Compose until this is resolved. See [`docs/kubernetes-deployment.md`](docs/kubernetes-deployment.md).

## Known limitations

- **Shared AES key.** Ballot and tally hold the same key. Anyone with the key and either the `votes` table or the `vote.cast` topic can read every vote.
- **Possible voter-to-vote link.** A source comment mentions a `ballot_token_map` table. Confirm that it does not exist before claiming vote anonymity.
- **OTPs travel through Kafka** in `notification.requested` and may be retained by the broker.
- **One database superuser** is used by every service, so audit "append-only" is enforced only in application code. Use one role per database.
- **Every container receives every secret** (`env_file: .env`).
- **All service ports are published** in the Compose stack, so identity headers can be forged by bypassing the gateway.
- **Facial verification is not implemented.** identity-service returns `MANUAL_REVIEW` for every name match.
- **Biometric authentication** relies on the device. The server cannot verify a fingerprint.
- **The hash chain is tamper-evident, not tamper-proof.** Add external checkpoints to detect a full rewrite. A voter's receipt cannot be matched against the tally export.
- **No dead-letter handling for `vote.cast`.** A `vote.cast` event that repeatedly fails to decrypt may be retried indefinitely.
- **`clientIdempotencyKey` is accepted but not enforced**, so a voter whose network dropped cannot tell whether their first vote went through.
- **`GET /ballot/me` returns offices but no candidate lists** (no `CandidateServiceClient` yet).
- **Senate and House eligibility** works only for Lagos and Kano, where the LGA mapping is seeded. Elsewhere those races are not available.
- **`votedCount` in `/voters/stats` is always 0.**
- **Tally cost grows quadratically** with votes per office.
- **Super Admin password is printed to the log** on first start.
- **No `.env.example` completeness guarantee, no CI, no per-service secrets, no TLS between services, and no verified backup automation.**
- **The React Native client is not implemented.**
- **No `/ws` route at the gateway** for live results.
- **OTP resend is not implemented.** The design is documented in the [OTP resend addendum](#otp-resend--design-addendum-deferred-not-implemented); do not advertise `POST /auth/otp/resend` as an available endpoint until it has been implemented and tested.
- **Email delivery needs end-to-end verification.** SMTP configuration and a healthy indicator do not alone prove successful delivery to a recipient's inbox.

The threat model lists these with priorities: [`docs/security-threat-model.md`](docs/security-threat-model.md).

## Documentation

| Document | Status |
|---|---|
| [`docs/architecture-overview.md`](docs/architecture-overview.md) | Done |
| [`docs/architecture-decisions.md`](docs/architecture-decisions.md) | Done |
| [`docs/event-contracts.md`](docs/event-contracts.md) | Done |
| [`docs/database-design.md`](docs/database-design.md) | Done |
| [`docs/requirements-traceability.md`](docs/requirements-traceability.md) | Done |
| [`docs/security-threat-model.md`](docs/security-threat-model.md) | Done |
| [`docs/voting-integrity-limitations.md`](docs/voting-integrity-limitations.md) | Done |
| [`docs/privacy-and-retention.md`](docs/privacy-and-retention.md) | Done |
| [`docs/local-development.md`](docs/local-development.md) | Done |
| [`docs/environment-configuration.md`](docs/environment-configuration.md) | Done |
| [`docs/testing-guide.md`](docs/testing-guide.md) | Done |
| [`docs/docker-guide.md`](docs/docker-guide.md) | Done |
| [`docs/kubernetes-deployment.md`](docs/kubernetes-deployment.md) | Written; Kubernetes manifests remain unverified |
| [`docs/backup-and-restore.md`](docs/backup-and-restore.md) | Written; restore drill not yet confirmed |
| [`docs/incident-response.md`](docs/incident-response.md) | Done |
| [`docs/troubleshooting.md`](docs/troubleshooting.md) | Done |
| [`docs/api-reference.md`](docs/api-reference.md) | Done |
| [`docs/swagger-openapi-guide.md`](docs/swagger-openapi-guide.md) | Done |
| [`docs/brevo-setup.md`](docs/brevo-setup.md) | Setup guide; verify against current implementation |
| [`docs/batch10-summary.md`](docs/batch10-summary.md) | Done |
| [`docs/batch11-summary.md`](docs/batch11-summary.md) | Done |
| `docs/batch4-summary.md` to `docs/batch8-summary.md` | Done |

Documentation status indicates that the documents have been written; it does not mean that every procedure, deployment, integration, or recovery drill has been executed successfully. Confirm the filenames in the repository and keep links consistent if any files are renamed.

## Contributing

This is a personal project. There is no external contribution process.

## License

Not yet decided. Until a license file is added, all rights are reserved.

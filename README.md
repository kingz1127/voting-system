# Nigerian Political Voting System

A personal, educational microservices voting platform that models Nigerian election structures: Presidential, Governor, Senate, House of Representatives, Chairman, and Councillor.

## Status — Read This First

- **This is NOT an official Nigerian election system.**
- **This is NOT affiliated with INEC.**
- **This is NOT connected to NIMC.**
- **This is NOT suitable for legally binding public elections.**
- The "App Identity Number" issued by this system is **not a Nigerian National Identification Number**. It is issued entirely within this application and has no legal standing.

This project is a personal, portfolio, and learning exercise. Any real use should be limited to simulations, non-official association elections (student unions, cooperatives, clubs), and educational demonstrations. It has not been independently security-audited.

See [`docs/voting-integrity-limitations.md`](docs/voting-integrity-limitations.md).

## Project State

| Batch | Scope | Status |
|---|---|---|
| 1 | Shared module (`votingapp-common`) | ✅ Complete |
| 4 | Election and candidate services | ✅ Complete |
| 5 | Voter service | ✅ Complete |
| 6 | Ballot service | ✅ Complete |
| 7 | Tally service | ✅ Complete |
| 8 | Live results, notification, and audit | ✅ Complete |
| 9 | API Gateway | ✅ Complete |
| 10.1 | Dockerfiles for all 12 modules and base Compose file | ✅ Complete |
| 10.2 | Foundational services: identity, auth, election, candidate | ✅ Complete — verified |
| 10.3 | Voting-flow services: voter, ballot, tally, live results | ✅ Complete — verified |
| 10.4 | Dispatch, audit, gateway, and full 14-container stack | ✅ Complete — verified |
| 10.5 | Kubernetes manifests | 🟡 Written, **not verified** — see [Kubernetes](#kubernetes) |
| 11 | Final documentation | ✅ Documentation set written; runtime and implementation verification remain separate |
| **12** | **PR 1–3b: production-readiness hardening** | ✅ Applied and verified as documented below |
| **13** | **SUPPORT role, facial cross-check, pagination, revocation** | ✅ Applied |
| 13 | GitHub Workflows CI (backend + frontend web + mobile) | ✅ `.github/workflows/{backend-ci,frontend-ci,deploy-pages}.yml` |
| 14 | Web hosting — GitHub Pages (primary), Render free (fallback) | ✅ `deploy-pages.yml`, `vite.config.ts` base |
| 15 | Supabase — backend database (`SUPABASE_DB_URL`/`USER`/`PASSWORD`) | ✅ Documented in `.env.example`, `render.yaml` |
| 16 | Mobile builds (EAS) + QR code install page | ✅ `eas.json`, `eas-cli`, `public/install.html` |

All 14 containers ran healthy, and all 11 backend services answered `UP` on `/actuator/health` in the local Docker Compose stack. Docker Compose is the supported local runtime.

### Recent Fixes & Improvements

- **Live results page no longer crashes on empty snapshot** (`GET /live-results/{cycleId}/{officeId}/snapshot` returns 404 when no votes tallied yet). The frontend now handles 404/410 gracefully — shows "No votes tallied yet" instead of a JavaScript `TypeError`. See `frontend/apps/web/README.md` and `frontend/apps/mobile/README.md`.
- **WebSocket CORS duplicate header fixed.** Removed `setAllowedOriginPatterns("*")` from the tally-service STOMP endpoint so the gateway's `globalcors` is the sole source of `Access-Control-Allow-Origin`. SockJS `/ws/info` no longer blocked by the browser.
- **Stricter selfie validation.** Face photos now require: minimum 300×300 px, maximum 4000×4000 px, aspect ratio 0.75–1.33, and real image content (magic bytes verified). Client-side pre-validation gives immediate feedback; backend rejects invalid uploads with HTTP 400. `selfieRef` must match a valid storage path format.
- **Voter ID card download & share (web + mobile).** Signed-in voters can generate a 2-page DEMO voter ID card PDF. Web: `/voter/profile` → "Create Card PDF" opens the browser print dialog (choose "Save as PDF") or "Share" copies the AIN to clipboard. Mobile: Voter Profile screen → "Download or Share Demo Card as PDF" opens the native share sheet (Save to Files / Downloads). Every card is marked "DEMO — NOT AN OFFICIAL DOCUMENT — NOT AFFILIATED WITH INEC." See `frontend/apps/web/README.md` and `frontend/apps/mobile/README.md`.
- **SUPPORT role added.** New `SUPPORT` role alongside `SUPER_ADMIN`, `ADMIN`, and `VOTER`. SUPPORT owns the voter review queue (`/voters/pending-review`, `/voters/{id}/decision`) — SUPPORT can approve or reject voters and resend OTPs. ADMIN and SUPER_ADMIN are intentionally excluded from support pages. SUPPORT can view voter selfies during manual identity verification.
- **Election force-close protection.** A Super Admin can no longer force-close an election that is already ACTIVE. Force-close is only permitted on SCHEDULED elections; an ACTIVE election must run to its scheduled end time.
- **Anti-manipulation approval guard.** An admin/SUPPORT cannot approve a voter profile flagged as a duplicate or manipulation suspect (e.g. same name across states, suspicious selfie risk score). Such profiles must be rejected or escalated.
- **Facial cross-check at vote time.** Before casting a ballot, the voter must complete a live facial cross-check against the selfie on file. A short-lived, single-use `facialMatchToken` is required on `POST /votes`; without it the vote is rejected.
- **Pagination everywhere.** All list endpoints are now paginated: `GET /voters` (registry), `GET /voters/pending-review` (support queue), `GET /elections` (election cycles). Filtering by state, LGA, and verification status is supported. Default page size 20, max 100.
- **Selfie quality requirements raised.** Minimum selfie resolution raised from 300×300 to 600×600 px. Backend brightness validation rejects under-exposed or over-exposed photos. Client-side capture must enforce: full face + both eyes visible, no glasses/masks/objects, clear well-lit background, no other people in frame.
- **Revoked accounts fully blocked.** New `REVOKED` account status. Revoked accounts (voter, admin, support, candidate) cannot re-register or vote. Registration checks revocation status fail-closed. Revoked users are told to contact support or Super Admin.

### What PR 1–3b delivered

Four coordinated changes were applied to bring the backend into compliance with the project's implementation prompt, a specification describing identity, authentication, notification, and voting requirements.

- **PR 1 — Notification-service SMTP infrastructure.** Real `SmtpEmailProvider` (Brevo-compatible), HTML and plaintext templates for five notification types, Kafka-level retries with `ExponentialBackOffWithMaxRetries` and a dead-letter topic, extended `notification_log` with `attempt_count`, `failure_category`, `provider_message_id`, and `next_retry_at`, and an `/actuator/health` `emailProvider` component. **Verified end-to-end:** a real registration produced an email delivered through Brevo to a real inbox.
- **PR 2 — Identity-service email verification.** New `EMAIL_VERIFIED` status, distinct from identity verification; `email_verification_token` table with hashed OTPs, single-use tokens, expiry, attempt limits, and resend rate limits; duplicate prevention for email and normalized name plus date of birth; `/identity/verify-email` and `/identity/{id}/resend-verification` endpoints; and a hard gate: `/identity/verify` returns `EMAIL_NOT_VERIFIED` for unverified identities.
- **PR 3a — Auth-service safe additive changes.** `/auth/otp/resend` endpoint with anti-enumeration and per-user rate limiting, rate limiting wired into login, JWT signing key required outside the `dev` profile, and a separate `/internal/has-scope` endpoint for service-to-service authorization.
- **PR 3b — Auth-service behavioural changes.** Recovery flow hardened with generic `202` responses for unknown emails, email-based recovery lookup requiring the new `user_account.email` column, `RECOVERY_ALERT` notification published on recovery start, and password reset plus session invalidation on recovery completion. `DevDataSeeder` was replaced with `SuperAdminBootstrapSeeder`, which is environment-variable-driven, uses no hardcoded password, and runs in all profiles.

Test counts in this README come from actual test runs in the project's history. Re-run the relevant module before claiming a change has passed verification. See [`docs/testing-guide.md`](docs/testing-guide.md).

**Important:** Complete documentation does not mean every feature is implemented, security-hardened, or independently verified. Deferred work and known limitations are listed below.

## Repository Layout

```text
nigerian-voting-system/
├── backend/                         Spring Boot microservices (Java 17)
│   ├── pom.xml                      Parent POM (aggregator)
│   ├── .env                         Local environment (gitignored)
│   ├── .env.example                 Environment variable template
│   ├── docker-compose.yml           Full 14-container local stack
│   ├── docker-compose.override.yml  Local memory limits
│   ├── Dockerfile.runtime           Runtime-only image build
│   ├── infrastructure/
│   │   └── docker/postgres/init/
│   │       └── 01-create-dbs.sql    Creates the 9 service databases
│   ├── k8s/                         Kubernetes manifests (unverified)
│   ├── k8s-fixed/                   Manifests with longer startup probes
│   │                                 and resource limits (unverified)
│   ├── votingapp-common/            Shared enums, DTOs, events, constants
│   ├── identity-service/            App Identity Number and email verification
│   ├── auth-service/                Login, JWT, OTP, sessions, recovery
│   ├── election-service/            Election cycles, offices, parties
│   ├── candidate-service/           Candidate registration and approval
│   ├── voter-service/               Voter profiles, verification, turnout
│   ├── ballot-service/              Ballot generation and vote casting
│   ├── tally-service/               Vote aggregation and hash-chained tally
│   ├── live-results-service/        WebSocket and REST aggregate results
│   ├── notification-service/        Event-driven email and SMS dispatch
│   ├── audit-service/               Append-only audit log
│   └── api-gateway/                 Single entry point
├── docs/                            Architecture, security, operations
├── .gitignore
└── README.md
```

The React Native client (`voting-app/`) does not exist yet.

### Backend Modules

| Module | Purpose | Historical test status |
|---|---|---|
| `votingapp-common` | Shared enums, DTOs, events, constants | ✅ |
| `identity-service` | App Identity Number issuance, email verification, internal verification | ✅ |
| `auth-service` | Login, JWT, OTP, sessions, recovery, admin assignments, Super Admin seeder | ✅ |
| `election-service` | Election cycles, offices, parties | ✅ |
| `candidate-service` | Candidate registration and approval | ✅ |
| `voter-service` | Voter profiles, verification, turnout, districts | ✅ |
| `ballot-service` | Ballot generation and vote casting | ✅ |
| `tally-service` | Vote aggregation and hash-chained tally | ✅ |
| `live-results-service` | Real-time aggregate results using WebSocket and REST | ✅ |
| `notification-service` | Event-driven email and SMS dispatch | ✅ |
| `audit-service` | Append-only audit log | ✅ |
| `api-gateway` | Single entry point and routing | ✅ |

Test counts are listed per module in `target/surefire-reports/` after a test run.

The historical **329-test** figure predates PR 1–3b. The current total is higher. Run `mvn test` from `backend/` to obtain the current count.

## Prerequisites

- **JDK 17.** Both `java -version` and `mvn -version` must report Java 17.
- **Maven 3.9 or later.**
- **Docker Desktop.** Required for the local stack and Testcontainers tests.
- **Docker memory:**
  - Running the stack: approximately 2 GB was observed for all 14 containers, so a 4 GB Docker memory limit works for the observed setup.
  - Running the full test suite (`mvn test`): at least 8 GiB is recommended.
- **Brevo account:** required for real email delivery. Free-plan limits and eligibility can change; check Brevo's current terms. Setup is documented in [`docs/brevo-setup.md`](docs/brevo-setup.md).

### Windows Notes

Use `curl.exe`, not `curl`. In PowerShell, `curl` is an alias for `Invoke-WebRequest` and rejects common `curl` flags such as `-X`, `-H`, and `-d`.

For JSON request bodies, put the JSON in a file and use `--data-binary "@file.json"`.

Port `8085` may be taken by `ScpTrayApp.exe`, and port `8080` may be taken by IIS or other development servers. Check with:

```powershell
netstat -ano | findstr :8085
netstat -ano | findstr :8080
```

If a host port is taken, use `docker exec` for health checks or resolve the port conflict.

A native PostgreSQL service on port `5432` can intercept host connections. Identify the correct service before stopping it. Run service-management commands from an Administrator terminal.

On an 8 GB laptop, limit WSL2 so Windows retains memory:

```powershell
Set-Content -Path "$env:USERPROFILE\.wslconfig" -Value "[wsl2]`nmemory=4GB`nprocessors=4`nswap=4GB" -Encoding ascii
wsl --shutdown
```

Restart Docker Desktop, then check:

```powershell
docker info --format "{{.MemTotal}}"
```

Approximately 4.1 billion bytes was observed in the documented setup.

## Local Docker Stack

### What Runs

`backend/docker-compose.yml` defines 14 containers on one Docker network.

| Container | Service | Port | Role |
|---|---|---|---|
| `votingapp-postgres` | PostgreSQL | `5432` | All 9 service databases |
| `votingapp-redis` | Redis | `6379` | Sessions, rate limits, OTP |
| `votingapp-kafka` | Kafka | `9092`, `29092` | Event bus using single-node KRaft |
| `votingapp-identity` | Identity service | `8082` | App Identity Numbers and email verification |
| `votingapp-auth` | Auth service | `8083` | Login, JWT, OTP, recovery |
| `votingapp-election` | Election service | `8084` | Election cycles and offices |
| `votingapp-candidate` | Candidate service | `8085` | Candidate approval |
| `votingapp-voter` | Voter service | `8086` | Voter profiles and verification |
| `votingapp-ballot` | Ballot service | `8087` | Vote casting and encryption |
| `votingapp-tally` | Tally service | `8088` | Counting and hash chain |
| `votingapp-live-results` | Live results service | `8089` | WebSocket aggregate results |
| `votingapp-notification` | Notification service | `8090` | Email and SMS dispatch |
| `votingapp-audit` | Audit service | `8091` | Append-only audit log |
| `votingapp-gateway` | API Gateway | `8080` | Single entry point |

### Start

From `backend/`:

```bash
docker compose up -d --no-build
```

`--no-build` uses the images already available locally instead of rebuilding them.

The first startup takes approximately 4–6 minutes because each service runs its Flyway migrations against an empty database.

On a machine with a 4 GB Docker memory limit, start in groups and check `docker stats --no-stream` between groups:

```bash
docker compose up -d --no-build identity-service
docker compose up -d --no-build auth-service
docker compose up -d --no-build election-service candidate-service voter-service
docker compose up -d --no-build ballot-service tally-service
docker compose up -d --no-build notification-service audit-service
docker compose up -d --no-build live-results-service
docker compose up -d --no-build --no-deps api-gateway
```

The gateway normally waits for its dependent services unless `--no-deps` is supplied.

### Verify

```bash
docker compose ps
```

Expect 14 containers, all healthy in the previously verified setup.

In PowerShell, check all service ports at once:

```powershell
8080,8082,8083,8084,8085,8086,8087,8088,8089,8090,8091 | ForEach-Object {
    "$_ -> " + (curl.exe -s "http://localhost:$_/actuator/health")
}
```

Each service should return a response containing `"status":"UP"`.

**Health-check limitation:** `UP` means the Actuator health endpoint answers. It does not prove that all business operations work. For email, the health endpoint on port `8090` includes an `emailProvider` component that checks SMTP connectivity when configured.

### Stop

```bash
docker compose down
```

This stops the containers but retains their data.

```bash
docker compose down -v
```

This stops the containers and **deletes the associated Compose volumes**, including database data.

Commands such as `docker compose down -v`, `docker system prune -a`, and a Docker Desktop factory reset can destroy data or images. Back up first using [`docs/backup-and-restore.md`](docs/backup-and-restore.md).

### Build Images

The service Dockerfiles are multi-stage and download Maven dependencies inside Docker. On an unstable network, these builds may fail partway through and discard downloaded dependencies.

A more reliable route is to build the Java artifacts first:

```powershell
mvn -B -Dmaven.test.skip=true package
docker build -f Dockerfile.runtime --build-arg SERVICE=ballot-service -t voting/ballot-service:dev .
docker compose up -d --no-build --force-recreate ballot-service
```

`Dockerfile.runtime` and the loop for building all images are documented in [`docs/docker-guide.md`](docs/docker-guide.md).

Build images one at a time. Parallel Maven builds may be killed by the operating system if memory is exhausted.

**Tests are skipped in this build path.** Run tests separately before treating a build as verified.

## Environment Variables

`backend/.env` is gitignored. Docker Compose reads it and passes configured environment variables to the containers. `backend/.env.example` is the template.

Copy the template:

```bash
cp backend/.env.example backend/.env
```

Replace placeholders with valid values. Generate secrets using:

```bash
openssl rand -base64 32
```

See [`docs/env-example.md`](docs/env-example.md) for the full variable reference and [`docs/environment-configuration.md`](docs/environment-configuration.md) for configuration details.

### Required Variables

| Variable | Purpose | If missing or incorrect |
|---|---|---|
| `JWT_SIGNING_KEY` | Signs access tokens | Auth service refuses to start outside the `dev` profile |
| `AUTH_INTERNAL_SERVICE_TOKEN` | Shared secret for `/internal/**` endpoints | Protected internal calls fail closed |
| `IDENTITY_SERVICE_TOKEN` | Shared secret for `/identity/verify` | Internal identity verification returns `403` when the token is missing or invalid |
| `BALLOT_AES_KEY` | Encrypts ballots at rest | Ballot service cannot encrypt |
| `TALLY_AES_KEY` | Decrypts ballots for tally | Tally service cannot decrypt |
| `POSTGRES_PASSWORD` | PostgreSQL superuser password | Database connections fail |
| `*_DB_PASSWORD` | Per-service database password, where configured | The affected service may fail to connect |

`BALLOT_AES_KEY` and `TALLY_AES_KEY` must be byte-identical if the current implementation uses the same encryption key in both services. Ballot encryption and tally decryption will fail if the values differ.

### Optional — Email Through Brevo

See [`docs/brevo-setup.md`](docs/brevo-setup.md) for the complete walkthrough. Without valid SMTP configuration, real email delivery will not work.

| Variable | Purpose |
|---|---|
| `BREVO_SMTP_HOST` | `smtp-relay.brevo.com` |
| `BREVO_SMTP_PORT` | `2525` (documented as recommended; ports `587` and `465` may also work depending on configuration) |
| `BREVO_SMTP_USERNAME` | Brevo login email, not the sender address |
| `BREVO_SMTP_PASSWORD` | Brevo SMTP key, not the account password |
| `EMAIL_FROM` | Must be a Brevo-verified sender address |
| `EMAIL_FROM_NAME` | `Nigerian Voting System (Demo)` |
| `EMAIL_REPLY_TO` | Reply address |
| `EMAIL_SUPPORT_ADDRESS` | Address shown in email footers |
| `FRONTEND_BASE_URL` | Base URL used for verification and recovery links |
| `EMAIL_PROVIDER` | `smtp` by default in the documented configuration; use `logging` for development without email |

If `EMAIL_PROVIDER=logging`, no real email is sent. `LoggingEmailProvider` logs a redacted summary, including the masked recipient, subject, and body length. It does not log the full email body, so OTPs are not visible in notification-service logs.

For local OTP debugging, adding `dev` to `SPRING_PROFILES_ACTIVE` may enable OTP logging in the originating service (`identity-service` or `auth-service`), not the notification service. Confirm this behavior in the actual configuration.

**Never enable OTP logging in production.**

### Optional — Super Admin Bootstrap

| Variable | Purpose |
|---|---|
| `SUPER_ADMIN_BOOTSTRAP_PASSWORD` | Initial Super Admin password; minimum 12 characters |
| `SUPER_ADMIN_EMAIL` | Initial Super Admin email; required for recovery |

When both are set on first startup and no Super Admin exists, the seeder creates the account. If a Super Admin already exists, the bootstrap values are ignored.

See [`docs/super-admin-bootstrap.md`](docs/super-admin-bootstrap.md).

### Optional — Development Conveniences

| Variable | Purpose |
|---|---|
| `SPRING_PROFILES_ACTIVE` | Use `docker` for Compose; add `,dev` for documented development conveniences such as OTP logging and Swagger |
| `KAFKA_AUTO_CREATE_TOPICS_ENABLE` | `true` in development; `false` in production when topics are provisioned explicitly |
| `COMPOSE_PROJECT_NAME` | Prefixes container names; default `votingapp` |

Never commit `.env`. Never paste its contents into chat, tickets, pull requests, or documentation.

The current configuration passes every variable from the shared environment file to every container, and every service connects to PostgreSQL as the `postgres` superuser. These are documented security limitations. See [`docs/environment-configuration.md`](docs/environment-configuration.md).

## Email Through Brevo — Notification Service

The notification service sends transactional email through Brevo SMTP. Setup is documented in [`docs/brevo-setup.md`](docs/brevo-setup.md).

### Status — Verified End-to-End

The integration has been exercised against real Brevo infrastructure:

1. A real registration through `/identity/register` triggered an email that arrived in a real inbox.
2. `notification_log` recorded delivery with `status = ACCEPTED_BY_PROVIDER` and `attempt_count = 1`.
3. `/actuator/health` on port `8090` reported `emailProvider: UP` with SMTP host, port, and sender details.
4. `/identity/verify-email` succeeded with the OTP received by email.
5. `/identity/verify`, the voter-registration gate, transitioned from `EMAIL_NOT_VERIFIED` to `MANUAL_REVIEW` after email verification.

This verifies the documented pipeline:

`identity-service → Kafka → notification-service → Brevo → recipient inbox`

However, `ACCEPTED_BY_PROVIDER` does not guarantee inbox delivery for every message. Inbox placement depends on the recipient's provider, spam filters, and sender reputation. Confirm delivery in the recipient's inbox or Brevo's activity log before treating a particular email as delivered.

### Configuration

Create a Brevo account with a verified sender address.

Add the following to `backend/.env`:

```dotenv
BREVO_SMTP_HOST=smtp-relay.brevo.com
BREVO_SMTP_PORT=2525
BREVO_SMTP_USERNAME=your-brevo-login-email
BREVO_SMTP_PASSWORD=your-brevo-smtp-key
EMAIL_FROM=your-verified-sender-address
EMAIL_FROM_NAME=Nigerian Voting System (Demo)
EMAIL_REPLY_TO=your-reply-address
EMAIL_SUPPORT_ADDRESS=your-support-address
FRONTEND_BASE_URL=http://localhost:3000
EMAIL_PROVIDER=smtp
```

Replace every example value with the appropriate real value. Do not commit the resulting `.env` file.

Restart the notification service:

```bash
docker compose up -d --no-build --force-recreate notification-service
```

### Verify SMTP Health

In PowerShell:

```powershell
curl.exe -s http://localhost:8090/actuator/health | Select-String "emailProvider"
```

The expected result contains `"emailProvider":{"status":"UP",...}`.

If the component reports `DOWN`, see the troubleshooting section in [`docs/brevo-setup.md`](docs/brevo-setup.md).

### Retry and Delivery Tracking

**Kafka-level retries:** `ExponentialBackOffWithMaxRetries` retries failed notification processing. Events that repeatedly fail are routed to the relevant dead-letter topic, named using the documented `<topic>.DLT` convention.

**Attempt tracking:** `notification_log` records:

- `attempt_count`
- `failure_category` (`TRANSIENT` or `PERMANENT`)
- `error_message` (first line, truncated and sanitized)
- `provider_message_id` (may be `null` with SMTP)
- `next_retry_at`
- `last_attempt_at`
- `sent_at`

**Status lifecycle:** `PENDING → PROCESSING → ACCEPTED_BY_PROVIDER`, or `RETRY_SCHEDULED` / `FAILED` for retryable or permanent failures.

**Idempotency:** `notification_log.id` equals the event's `requestId`. Duplicate Kafka deliveries are intended to be no-ops.

### Deferred — Scope C

The following are documented limitations, not completed capabilities:

- **Plaintext OTPs in Kafka.** `NotificationRequestedEvent.templateData` carries the plaintext OTP, and the broker may retain it. A future improvement should pass a `verificationRef` UUID instead and fetch the OTP from the originating service at send time.
- **No automatic OTP reissue after delivery failure.** If notification delivery fails after all retries, the event goes to the dead-letter topic. The user must request a new code through `POST /auth/otp/resend` (auth service) or `POST /identity/{id}/resend-verification` (identity service).
- **No Brevo delivery webhooks.** `DELIVERED` and `BOUNCED` statuses exist in the enum but are not populated by this SMTP integration alone. Confirming delivery requires webhooks and an appropriately secured, publicly reachable endpoint.
- **No transactional outbox.** Notifications are published from within the calling service's transaction. A crash between database commit and Kafka publish can lose the event. The proposed improvement adds an outbox to auth-service and identity-service.

## Super Admin Bootstrap

The first `SUPER_ADMIN` account is created by `SuperAdminBootstrapSeeder` on auth-service startup, subject to the following conditions:

1. No account with `loginId = "superadmin"` exists.
2. `SUPER_ADMIN_BOOTSTRAP_PASSWORD` is set in `.env`.
3. `SUPER_ADMIN_EMAIL` is set in `.env`.
4. `SUPER_ADMIN_BOOTSTRAP_PASSWORD` is at least 12 characters long.

If a condition is unmet, the seeder logs a warning and the service starts without creating a Super Admin. Admin endpoints may return `403` until an administrator account exists.

The password is not printed to the log. It is read from `.env`. This replaces earlier behavior that printed a random password to the log, which was a security anti-pattern.

See [`docs/super-admin-bootstrap.md`](docs/super-admin-bootstrap.md) for:

- Creating the initial account.
- Migrating from the old `DevDataSeeder`, which used a hardcoded `admin` account and has been removed.
- Concurrency and idempotency guarantees.

### Log In

Create a temporary JSON request file in PowerShell:

```powershell
Set-Content -Path login.json -Encoding ascii -Value '{"loginId":"superadmin","password":"YOUR_BOOTSTRAP_PASSWORD","deviceId":"dev","forceLogout":false}'
curl.exe -X POST http://localhost:8080/auth/login -H "Content-Type: application/json" --data-binary "@login.json"
Remove-Item login.json
```

Replace `YOUR_BOOTSTRAP_PASSWORD` with the password configured in `.env`. Do not commit the temporary file.

The response should include an `accessToken`. Send it in the `Authorization` header:

```http
Authorization: Bearer YOUR_ACCESS_TOKEN
```

### If You Lose the Password

Updating `SUPER_ADMIN_BOOTSTRAP_PASSWORD` in `.env` and restarting auth-service does **not** reset an existing account. The seeder is idempotent and does not overwrite an existing Super Admin's password.

For a disposable local demo database, you may delete the account and let the seeder recreate it:

```bash
docker exec votingapp-postgres psql -U postgres -d auth -c "DELETE FROM user_account WHERE role = 'SUPER_ADMIN';"
docker compose restart auth-service
```

This is destructive and may fail if foreign-key constraints or the actual schema differ. Use it only against a disposable local database after confirming the table, role representation, and dependent records. **Never run it against a database containing data you care about.**

For a shared deployment, use the account-recovery flow if the Super Admin has a configured email address:

1. `POST /auth/recovery/start` with the email.
2. Complete the configured recovery, OTP, biometric, and cooling-off steps.

See [`docs/auth-service-security.md`](docs/auth-service-security.md).

## Public API Paths

The gateway on port `8080` routes bare path prefixes. There is no `/api/v1` prefix in the documented routing.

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

Internal `/internal/**` endpoints exist on auth-service and identity-service for service-to-service calls. They are not routed through the gateway and are authenticated through `X-Service-Token`.

Gateway rate-limit defaults are documented as:

- 60 requests per minute per IP for anonymous callers.
- 120 requests per minute per authenticated user.
- 10 requests per minute per IP for login.

Confirm the active configuration before relying on these values.

A fuller inventory is available in [`docs/api-reference.md`](docs/api-reference.md).

Swagger UI is available at:

```text
http://localhost:<service-port>/swagger-ui/index.html
```

Swagger requires the development profile in the documented setup. See [`docs/swagger-openapi-guide.md`](docs/swagger-openapi-guide.md).

## Authentication Model

Only auth-service validates JWTs. Other services trust two headers set by the gateway:

- `X-User-Id`: UUID of the authenticated user.
- `X-User-Role`: `SUPER_ADMIN`, `ADMIN`, or `VOTER`.

The gateway strips these headers from inbound requests and sets them using the validated token.

**Production requirement:** only the gateway port should be publicly exposed.

In local development, every service port is published. Anyone who can reach those ports may be able to forge the headers and bypass gateway authentication and admin-scope checks. Do not expose the development stack to the internet or an untrusted network.

### Development-Only Direct Service Call

The following bypasses the gateway and is intended only to demonstrate the local development trust boundary:

```bash
curl -X POST http://localhost:8084/elections \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 00000000-0000-0000-0000-000000000001" \
  -H "X-User-Role: SUPER_ADMIN" \
  -d '{"year":2027,"startDateTime":"2027-06-01T00:00:00Z","endDateTime":"2027-06-15T00:00:00Z"}'
```

### Normal Call Through the Gateway

```bash
curl -X POST http://localhost:8080/elections \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_JWT" \
  -d '{"year":2027,"startDateTime":"2027-06-01T00:00:00Z","endDateTime":"2027-06-15T00:00:00Z"}'
```

Replace `YOUR_JWT` with a valid access token. These examples describe the documented request format; confirm the endpoint's exact request schema in the API reference before using it.

## Running Services Without Docker

Each service has a `dev` profile that enables Swagger UI and DEBUG logging in the documented setup.

Start only the infrastructure in Docker, then run the service you want locally:

```bash
docker compose up -d --no-build postgres redis kafka
docker compose stop identity-service auth-service election-service candidate-service voter-service ballot-service tally-service live-results-service notification-service audit-service api-gateway
mvn -pl <service-name> spring-boot:run -Dspring-boot.run.profiles=dev
```

Replace `<service-name>` with the relevant Maven module.

### Environment Variables Needed Outside Docker

| Variable | Value | Why |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | Enables Swagger and DEBUG logging in the documented setup |
| `JWT_SIGNING_KEY` | Value from `.env` | Must match the auth-service and gateway configuration |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:29092` | The Docker hostname `kafka:9092` does not resolve from the host; use the advertised host listener |
| `REDIS_HOST` | `localhost` | The Docker hostname `redis` does not resolve from the host |
| `REDIS_PORT` | `6379` | Explicit Redis port |
| `BALLOT_AES_KEY` | Value from `.env` | Used by ballot-service; must match tally configuration where shared-key encryption is used |
| `TALLY_AES_KEY` | Value from `.env` | Used by tally-service; must match ballot configuration where shared-key encryption is used |

Datasource URLs default to `localhost:5432` in the documented local setup, so PostgreSQL requires no URL override when running with those defaults.

## Building and Testing

Run these commands from `backend/`.

### Build

```bash
mvn -q -DskipTests clean install
```

### Run the Full Test Suite

```bash
mvn test
```

The full reactor historically takes approximately 20–40 minutes. Stop the Compose stack first if memory is constrained, and do not run `mvn test` from two terminals at once. Testcontainers may exhaust Docker memory.

### Test One Module

```bash
mvn -pl identity-service -am test
```

Replace `identity-service` with the relevant module when testing another service.

The project history records passing module tests, but test results can change as code and dependencies change. Re-run the relevant module before claiming a change has passed verification.

Test counts are available in each module's `target/surefire-reports/` after a run.

### Windows Build Note

`mvn clean` may fail to remove a `target/` directory while IntelliJ holds file handles. If a build behaves unexpectedly after a source change, close IntelliJ and remove the affected module's build output:

```powershell
Remove-Item -Recurse -Force <module>\target -ErrorAction SilentlyContinue
```

Replace `<module>` with the actual module directory.

## Security Invariants Enforced by Tests

The following rules are covered by tests documented as passing in the project's history. Re-run the tests to verify the current implementation.

### Vote Unlinkability — Schema

`VoterUnlinkabilityTest` checks that:

- `votes` has no `voter_id`, `user_id`, `app_identity_number`, `device_id`, `ip_address`, or `session_id`.
- `voter_ballot_status` has no `ballot_token`, `vote_id`, `encrypted_choice`, or `candidate_id`.
- No foreign key links the two tables.

These checks inspect column names and keys. They do not, by themselves, prove that the application cannot correlate a voter with a vote through other data.

### Vote Confidentiality

`votes.candidate_id` does not exist in the documented schema. The vote choice is stored as `encrypted_choice`, encrypted using AES-256-GCM.

### One Vote per Office

`VoteCastingConcurrencyTest` fires 100 concurrent inserts against `voter_ballot_status` and expects exactly one success.

### Tally Idempotency

`TallyIdempotencyUnderConcurrencyTest` runs 10 threads on the same `vote.cast` event and expects exactly one count.

### `vote.cast` Contains No Voter Identity

`VoteCastEventTest` fails if `voterId`, `deviceId`, `appIdentityNumber`, `userId`, `ipAddress`, or `voterEmail` is added to the event.

### Notification and Audit Do Not Read Vote Data

`TopicSubscriptionTest` fails if notification-service or audit-service subscribes to `vote.cast` or `tally.updated`.

This checks code subscriptions, not broker-level permissions or every possible information leak.

### Hash-Chain Tamper Detection

`HashChainEndToEndTest` and `HashChainServiceImplTest` detect edits to an earlier tally entry.

### Identity Email Verification Gates Voter Registration

`IdentityEmailVerificationIntegrationTest` verifies that `/identity/verify` returns `EMAIL_NOT_VERIFIED` for pending identities and `MANUAL_REVIEW` or `NAME_MISMATCH` after email verification.

### Identity Duplicate Prevention

`IdentityRegistrationServiceImplTest` verifies that duplicate email addresses and duplicate normalized name plus date-of-birth combinations are rejected.

### Auth Rate Limiting

`AuthServiceLoginRateLimitTest` and `OtpResendTest` verify anti-enumeration ordering for login and OTP resend flows.

### Recovery Anti-Enumeration

`RecoveryServiceImplTest` verifies that recovery requests for unknown email addresses return a UUID without throwing an exception.

### Super Admin Bootstrap

`SuperAdminBootstrapSeederTest` covers concurrent startup, missing credentials, and short passwords.

**Passing these tests does not establish overall election security, anonymity, legal compliance, or readiness for real voters.**

## Kubernetes

Manifests exist in:

- `backend/k8s`
- `backend/k8s-fixed`

**They are not verified.**

The first attempt crash-looped because services were killed by liveness probes while still starting on a resource-limited laptop. A longer startup probe addressed the probe problem, but a later crash with exit code `1` was not diagnosed.

The ConfigMap may not include every variable passed by Compose, such as per-service database URLs and `JWT_SIGNING_KEY`.

Use Docker Compose until the Kubernetes deployment has been successfully tested. See [`docs/kubernetes-deployment.md`](docs/kubernetes-deployment.md).

## Known Limitations

The following limitations are important to understand before using or extending this project.

### Cryptographic and Voting Integrity

- **Shared AES key:** Ballot and tally services hold the same key. Anyone who obtains the key and can access the relevant vote data may be able to decrypt vote choices.
- **Possible voter-to-vote link:** A source comment mentions a `ballot_token_map` table. Confirm whether the table exists and whether any correlation path remains before claiming vote anonymity.
- **Hash chain is tamper-evident, not tamper-proof:** External checkpoints are needed to detect a full rewrite. A voter's receipt cannot currently be matched against the tally export.
- **No dead-letter handling for `vote.cast`:** A `vote.cast` event that repeatedly fails to decrypt may be retried indefinitely.
- **Idempotency key not enforced:** `clientIdempotencyKey` is accepted but not enforced. A voter whose network connection drops cannot reliably tell whether the first vote was recorded.

### Voter Flow

- **Facial verification is not implemented:** identity-service returns `MANUAL_REVIEW` for every name match.
- **Biometric authentication relies on the device:** the server cannot independently verify a fingerprint.
- **Candidate lists are missing from the ballot response:** `GET /ballot/me` returns offices but no candidate lists because a `CandidateServiceClient` has not been implemented.
- **Senate and House eligibility is limited:** the current LGA mapping is seeded only for Lagos and Kano. Those races may not be available elsewhere.
- **Voter statistics are incomplete:** `votedCount` in `/voters/stats` is always `0`.
- **Tally performance:** the tally cost grows quadratically with the number of votes per office in the documented implementation.

### Infrastructure and Operations

- **One database superuser:** every service uses the PostgreSQL superuser. Audit append-only behavior is therefore enforced by application code rather than a separate restricted database role.
- **Secrets are shared too broadly:** every container receives every variable from the shared `.env` file.
- **All service ports are published:** callers can bypass the gateway and forge identity headers in the development Compose stack.
- **No CI pipeline is documented as implemented.**
- **No per-service secrets:** secret distribution has not been fully isolated by service.
- **No TLS between services:** service-to-service traffic is not fully protected by transport encryption in the documented setup.
- **Backup automation is not verified:** backup and restore procedures are documented, but the restore drill has not been confirmed as executed.
- **Kubernetes manifests are unverified.**

### Email Delivery — Scope C

- OTPs travel through Kafka in `notification.requested` and may be retained by the broker.
- There is no automatic OTP reissue after delivery failure. Users must request a new code using `POST /auth/otp/resend` or `POST /identity/{id}/resend-verification`.
- Brevo delivery webhooks are not implemented. `DELIVERED` and `BOUNCED` are not populated by the SMTP integration alone.
- There is no transactional outbox. A crash between database commit and Kafka publish can lose the notification event.

### Client and Routes

- Web client: React + Vite (`frontend/apps/web`), deployed to GitHub Pages.
- Mobile client: React Native 0.75.4 (`frontend/apps/mobile`), Android (minSdk 23 / targetSdk 34) and iOS, built via EAS cloud builds. Install page: `frontend/apps/web/public/install.html` (QR code to download).
- There is no `/ws` route at the gateway for live results. The documented local WebSocket service is available directly on port `8089`.

### Identity and Authentication — Deferred Hardening

- **In-memory rate limiting:** rate limits are in-memory per instance. Multi-instance deployments need a distributed implementation, such as Bucket4j backed by Redis. Gateway per-IP limits are the primary documented defence.
- **BCrypt verification timing:** timing may leak account existence. The rate limiter bounds the burst rate, but a complete fix using dummy password verification on misses is tracked as `AUTH-TIMING-01`.

See [`docs/security-threat-model.md`](docs/security-threat-model.md) for the documented threats and priorities.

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
| [`docs/env-example.md`](docs/env-example.md) | Done — explains `.env.example` |
| [`docs/testing-guide.md`](docs/testing-guide.md) | Done |
| [`docs/docker-guide.md`](docs/docker-guide.md) | Done |
| [`docs/kubernetes-deployment.md`](docs/kubernetes-deployment.md) | Written; Kubernetes manifests remain unverified |
| [`docs/backup-and-restore.md`](docs/backup-and-restore.md) | Written; restore drill not yet confirmed |
| [`docs/incident-response.md`](docs/incident-response.md) | Done |
| [`docs/troubleshooting.md`](docs/troubleshooting.md) | Done |
| [`docs/api-reference.md`](docs/api-reference.md) | Done |
| [`docs/swagger-openapi-guide.md`](docs/swagger-openapi-guide.md) | Done |
| [`docs/brevo-setup.md`](docs/brevo-setup.md) | Done — verified end-to-end using Brevo SMTP |
| [`docs/identity-email-verification.md`](docs/identity-email-verification.md) | Done — added by PR 2 |
| [`docs/auth-service-security.md`](docs/auth-service-security.md) | Done — added by PR 3a |
| [`docs/super-admin-bootstrap.md`](docs/super-admin-bootstrap.md) | Done — added by PR 3b |
| [`docs/notification-reliability.md`](docs/notification-reliability.md) | Stub — Scope C content remains deferred |
| [`docs/batch10-summary.md`](docs/batch10-summary.md) | Done |
| [`docs/batch11-summary.md`](docs/batch11-summary.md) | Done |
| `docs/batch4-summary.md` through `docs/batch8-summary.md` | Done |

Documentation status means the documents have been written. It does not mean every procedure, deployment, integration, or recovery drill has been executed successfully.

## Deployment and Hosting

### Web (React + Vite)

See [`frontend/apps/web/README.md`](frontend/apps/web/README.md) for full local setup, environment variables, and deployment instructions.

- **Primary:** GitHub Pages. Push to `main` runs `.github/workflows/deploy-pages.yml`, which builds `frontend/apps/web` and deploys the `dist/` folder.
- **Fallback:** Render free tier. Your `render.yaml` (repo root) defines the backend services; the web static build can be added as a Render static site if Pages is unavailable.
- One-time: in GitHub repo Settings → Pages, set **Build and deployment → Source = GitHub Actions**.
- Install page (QR code): `<pages-url>/install.html` — serves `frontend/apps/web/public/install.html`.

### Mobile (React Native)

See [`frontend/apps/mobile/README.md`](frontend/apps/mobile/README.md) for full local setup, environment variables, EAS build instructions, and selfie requirements.

- Cloud builds via **EAS Build** (`frontend/apps/mobile/eas.json`), works from Windows (no Xcode/Android Studio needed locally).
- One-time: `cd frontend/apps/mobile && npx eas init` (links to your Expo account), then:
  - `npx eas build --platform android` → APK/AAB
  - `npx eas build --platform ios` → IPA (store builds need an Apple Developer account)
- After the first build, update the download URLs in `frontend/apps/web/public/install.html` so the QR codes point to your real APK/TestFlight links.

## GitHub Workflows (CI)

| Workflow | Triggers | What it does |
|---|---|---|
| `.github/workflows/backend-ci.yml` | push/PR on `main` (backend paths) | Java 17 + Maven `verify` across all backend modules |
| `.github/workflows/frontend-ci.yml` | push/PR on `main` (frontend paths) | Node 20: typecheck (shared + web + mobile), web vitest + vite build, mobile jest + eslint |
| `.github/workflows/deploy-pages.yml` | push to `main` (web paths) | Builds web and deploys to GitHub Pages |

All workflows use `concurrency` to cancel stale runs and run on `ubuntu-latest`.

## Supabase

Supabase is the **PostgreSQL database for the Java backend services** (not called directly by the frontend). Each backend service configures its datasource via:
- `SUPABASE_DB_URL`
- `SUPABASE_DB_USER`
- `SUPABASE_DB_PASSWORD`

These are wired through `render.yaml` (environment group `votingapp-supabase`) and each service's `application.yml` production profile. The frontend `.env.example` files document them (backend-only) so the full stack's env vars are visible in one place. Set them in Render / your backend host.

## Contributing

This is a personal project. There is no external contribution process.


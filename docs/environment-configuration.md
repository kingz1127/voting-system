# Environment Configuration

**Last updated:** Batch 11.2

Reference for every environment variable the system reads, which services read it, what it defaults to, and whether it's required in production.

## How environment variables are loaded

Two mechanisms read from `backend/.env`:

1. **Docker Compose** — `docker-compose.yml` uses `${VAR}` substitution to pass values into each container's environment.
2. **Spring Boot** — each service's `application.yml` uses `${VAR:default}` to read from the environment at startup.

**What this means in practice:**

- If you run the full stack via `docker compose up -d`, all environment variables come from `.env`.
- If you run a service from IntelliJ (outside Docker), **`.env` is not read**. You must set the variables explicitly in the IntelliJ run configuration's Environment variables field.

## Variable catalogue

### Compose-level

| Variable | Default | Set by | Read by | Notes |
|---|---|---|---|---|
| `COMPOSE_PROJECT_NAME` | `votingapp` | `.env` | Docker Compose | Prefixes all container and volume names |

### PostgreSQL

| Variable | Default | Required? | Read by | Notes |
|---|---|---|---|---|
| `POSTGRES_HOST` | `postgres` | Yes in Docker | All datasource URLs | Docker service name; `localhost` outside Docker |
| `POSTGRES_PORT` | `5432` | Yes | Same | |
| `POSTGRES_USER` | `postgres` | Yes | Postgres container, all services | Dev only — production uses per-service users |
| `POSTGRES_PASSWORD` | (empty) | Yes | Postgres container, all services | **Never commit a real password.** Generate for any non-local environment. |

### Per-service database URLs

Each service reads its own URL. The `default` in `application.yml` is `localhost:5432` (suitable for IntelliJ); the `.env` overrides to `postgres:5432` (Docker service name).

| Variable | Default in `application.yml` | `.env` value | Required? |
|---|---|---|---|
| `IDENTITY_DB_URL` | `jdbc:postgresql://localhost:5432/identity` | `jdbc:postgresql://postgres:5432/identity` | Yes |
| `IDENTITY_DB_USER` | `postgres` | `postgres` | Yes |
| `IDENTITY_DB_PASSWORD` | (dev password) | (same) | Yes |
| `AUTH_DB_URL` | `jdbc:postgresql://localhost:5432/auth` | `jdbc:postgresql://postgres:5432/auth` | Yes |
| `AUTH_DB_USER` | `postgres` | `postgres` | Yes |
| `AUTH_DB_PASSWORD` | (dev password) | (same) | Yes |
| `ELECTION_DB_URL` | `jdbc:postgresql://localhost:5432/election` | `jdbc:postgresql://postgres:5432/election` | Yes |
| `ELECTION_DB_USER` | `postgres` | `postgres` | Yes |
| `ELECTION_DB_PASSWORD` | (dev password) | (same) | Yes |
| `CANDIDATE_DB_URL` | `jdbc:postgresql://localhost:5432/candidate` | `jdbc:postgresql://postgres:5432/candidate` | Yes |
| `CANDIDATE_DB_USER` | `postgres` | `postgres` | Yes |
| `CANDIDATE_DB_PASSWORD` | (dev password) | (same) | Yes |
| `VOTER_DB_URL` | `jdbc:postgresql://localhost:5432/voter` | `jdbc:postgresql://postgres:5432/voter` | Yes |
| `VOTER_DB_USER` | `postgres` | `postgres` | Yes |
| `VOTER_DB_PASSWORD` | (dev password) | (same) | Yes |
| `BALLOT_DB_URL` | `jdbc:postgresql://localhost:5432/ballot` | `jdbc:postgresql://postgres:5432/ballot` | Yes |
| `BALLOT_DB_USER` | `postgres` | `postgres` | Yes |
| `BALLOT_DB_PASSWORD` | (dev password) | (same) | Yes |
| `TALLY_DB_URL` | `jdbc:postgresql://localhost:5432/tally` | `jdbc:postgresql://postgres:5432/tally` | Yes |
| `TALLY_DB_USER` | `postgres` | `postgres` | Yes |
| `TALLY_DB_PASSWORD` | (dev password) | (same) | Yes |
| `NOTIFICATION_DB_URL` | `jdbc:postgresql://localhost:5432/notification` | `jdbc:postgresql://postgres:5432/notification` | Yes |
| `NOTIFICATION_DB_USER` | `postgres` | `postgres` | Yes |
| `NOTIFICATION_DB_PASSWORD` | (dev password) | (same) | Yes |
| `AUDIT_DB_URL` | `jdbc:postgresql://localhost:5432/audit` | `jdbc:postgresql://postgres:5432/audit` | Yes |
| `AUDIT_DB_USER` | `postgres` | `postgres` | Yes |
| `AUDIT_DB_PASSWORD` | (dev password) | (same) | Yes |

**`live-results-service` and `api-gateway`** do not have datasources — they read no database variables.

### Redis

| Variable | Default | Required? | Read by | Notes |
|---|---|---|---|---|
| `REDIS_HOST` | `redis` | Yes in Docker | auth, gateway, voter, ballot, tally, live-results, notification, audit | Docker service name; `localhost` outside Docker |
| `REDIS_PORT` | `6379` | Yes | Same | |
| `REDIS_PASSWORD` | (empty) | No | Redis client config | Not set in dev — Redis has no authentication in dev |

### Kafka

| Variable | Default | Required? | Read by | Notes |
|---|---|---|---|---|
| `KAFKA_BOOTSTRAP_SERVERS` | `kafka:9092` | Yes | identity, auth, election, candidate, voter, ballot, tally, live-results, notification, audit | **Must be `localhost:9092` when running services from IntelliJ.** `kafka:9092` only resolves inside Docker. |
| `KAFKA_BROKER_ID` | `1` | No (Docker) | Kafka container only | |
| `KAFKA_LISTENER_SECURITY_PROTOCOL_MAP` | (see below) | Yes (Docker) | Kafka container only | Must include `CONTROLLER:PLAINTEXT` in KRaft mode |
| `KAFKA_ADVERTISED_LISTENERS` | `PLAINTEXT://kafka:9092,PLAINTEXT_HOST://localhost:29092` | Yes (Docker) | Kafka container only | Two listeners: internal (for services) and external (for host access) |
| `KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR` | `1` | No | Kafka container | Single-broker cluster |
| `KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR` | `1` | No | Kafka container | Same |
| `KAFKA_TRANSACTION_STATE_LOG_MIN_ISR` | `1` | No | Kafka container | Same |
| `KAFKA_AUTO_CREATE_TOPICS_ENABLE` | `true` | No | Kafka container | Topics auto-create on first publish |

**Full `KAFKA_LISTENER_SECURITY_PROTOCOL_MAP` value:**

```dotenv
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT,CONTROLLER:PLAINTEXT
```

If you omit `CONTROLLER:PLAINTEXT`, Kafka fails to start with:

```text
java.lang.IllegalArgumentException: No security protocol defined for listener CONTROLLER
```

## Service ports

| Variable | Default | Read by | Purpose |
|---|---|---|---|
| `IDENTITY_PORT` | `8082` | identity-service | HTTP port; also used by healthcheck |
| `AUTH_PORT` | `8083` | auth-service | Same |
| `ELECTION_PORT` | `8084` | election-service | Same |
| `CANDIDATE_PORT` | `8085` | candidate-service | Same; may conflict with `ScpTrayApp.exe` on Windows |
| `VOTER_PORT` | `8086` | voter-service | Same |
| `BALLOT_PORT` | `8087` | ballot-service | Same |
| `TALLY_PORT` | `8088` | tally-service | Same |
| `LIVE_RESULTS_PORT` | `8089` | live-results-service | Same |
| `NOTIFICATION_PORT` | `8090` | notification-service | Same |
| `AUDIT_PORT` | `8091` | audit-service | Same |
| `GATEWAY_PORT` | `8080` | api-gateway | Same |

## Service-to-service URLs

Read by the gateway to route requests. Read by some services to make inter-service calls.

| Variable | Default in `application.yml` | `.env` value | Read by |
|---|---|---|---|
| `IDENTITY_SERVICE_URL` | `http://localhost:8082` | `http://identity-service:8082` | gateway, auth, voter |
| `AUTH_SERVICE_URL` | `http://localhost:8083` | `http://auth-service:8083` | gateway, candidate |
| `ELECTION_SERVICE_URL` | `http://localhost:8084` | `http://election-service:8084` | gateway, ballot, tally |
| `CANDIDATE_SERVICE_URL` | `http://localhost:8085` | `http://candidate-service:8085` | gateway |
| `VOTER_SERVICE_URL` | `http://localhost:8086` | `http://voter-service:8086` | gateway, ballot |
| `BALLOT_SERVICE_URL` | `http://localhost:8087` | `http://ballot-service:8087` | gateway |
| `TALLY_SERVICE_URL` | `http://localhost:8088` | `http://tally-service:8088` | gateway, live-results |
| `LIVE_RESULTS_SERVICE_URL` | `http://localhost:8089` | `http://live-results-service:8089` | gateway |
| `NOTIFICATION_SERVICE_URL` | `http://localhost:8090` | `http://notification-service:8090` | gateway |
| `AUDIT_SERVICE_URL` | `http://localhost:8091` | `http://audit-service:8091` | gateway |

When running from IntelliJ, the `localhost` defaults in `application.yml` are correct — you don't need to override these. When running in Docker, `.env` overrides to Docker service names.

## JWT

| Variable | Default | Required? | Read by | Notes |
|---|---|---|---|---|
| `JWT_SIGNING_KEY` | (empty) | Yes | auth-service, api-gateway | Must be ≥ 32 bytes for HMAC-SHA256. Same value in both services. If empty in auth-service, an ephemeral random key is generated (WARN logged). If empty in gateway, the service refuses to start. |
| `JWT_ISSUER` | `votingapp-auth` | No | auth-service, gateway | Token issuer claim. Must match between issuer and verifier. |

**Dev key generation (Windows PowerShell):**

```powershell
[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))
```

Or with OpenSSL:

```bash
openssl rand -base64 32
```

## Vote encryption (AES-256)

| Variable | Default | Required? | Read by | Notes |
|---|---|---|---|---|
| `BALLOT_AES_KEY` | (empty) | Yes | ballot-service | Base64-encoded 32-byte AES key. If empty, ballot generates an ephemeral key (WARN logged) — votes become undecryptable on restart. |
| `TALLY_AES_KEY` | (empty) | Yes | tally-service | Base64-encoded 32-byte AES key. Must be byte-identical to `BALLOT_AES_KEY`. If empty, tally refuses to start (fail-closed). |

The two keys must be exactly the same string. One encrypts, the other decrypts. If they differ by even one character, every vote decryption fails.

## Email (Brevo SMTP)

| Variable | Default | Required? | Read by | Notes |
|---|---|---|---|---|
| `BREVO_SMTP_HOST` | `smtp-relay.brevo.com` | No (has default) | notification-service | Brevo's SMTP relay |
| `BREVO_SMTP_PORT` | `587` | No | notification-service | STARTTLS |
| `BREVO_SMTP_USERNAME` | (empty) | Yes for email to work | notification-service | Your Brevo account email |
| `BREVO_SMTP_PASSWORD` | (empty) | Yes for email to work | notification-service | Brevo SMTP key (not your account password) |

If these are unset, email sending fails. The `LoggingEmailProvider` fallback is not currently wired in — check the notification-service's configuration for the active provider.

### How to get Brevo SMTP credentials

1. Create a free Brevo account.
2. Go to **SMTP & API → SMTP** tab.
3. Copy the SMTP server, port, login, and SMTP key.
4. Paste into `.env`.

**Security note:** The SMTP key is a credential. Rotate it in the Brevo dashboard if it leaks. It is not covered by the JWT/AES rotation warnings because it's an external provider credential.

## Spring profiles

| Variable | Default | Read by | Notes |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `docker` | All services | `docker` disables Swagger (production-like). `dev` enables Swagger and DEBUG logging. Use `dev` for local development. |

### What changes between profiles

| Profile | Swagger | Logging | Default DB URL |
|---|---|---|---|
| `docker` | Disabled | INFO | Container DNS (`postgres:5432`) |
| `dev` | Enabled | DEBUG for `com.votingapp` | `localhost:5432` (host access) |
| (none — default) | Disabled | INFO | `localhost:5432` |

When running from IntelliJ, always set `SPRING_PROFILES_ACTIVE=dev`. Otherwise:

- Swagger is disabled — `/v3/api-docs` returns `404`.
- You'll see `No active profile set, falling back to "default"` in the startup log.

## Rate limiting (gateway only)

| Variable | Default | Read by | Notes |
|---|---|---|---|
| `RATE_LIMIT_ANON_PER_IP` | `60` | api-gateway | Requests per minute for unauthenticated clients |
| `RATE_LIMIT_AUTH_PER_USER` | `120` | api-gateway | Requests per minute for authenticated clients |
| `RATE_LIMIT_LOGIN_PER_IP` | `10` | api-gateway | Login attempts per minute per IP |

These are dev defaults. Production would tune based on expected traffic.

## Complete `.env.example`

Below is the template with placeholders. Copy to `.env` and fill in the secrets.

```dotenv
# ============================================================
# backend/.env
# Copy to .env and fill in secrets.
# NEVER commit .env to version control.
# ============================================================

COMPOSE_PROJECT_NAME=votingapp

# ---------- PostgreSQL ----------
POSTGRES_USER=postgres
POSTGRES_PASSWORD=<generate-a-strong-password>
POSTGRES_HOST=postgres
POSTGRES_PORT=5432

# ---------- Redis ----------
REDIS_HOST=redis
REDIS_PORT=6379

# ---------- Kafka ----------
KAFKA_BOOTSTRAP_SERVERS=kafka:9092
KAFKA_BROKER_ID=1
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT,CONTROLLER:PLAINTEXT
KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://kafka:9092,PLAINTEXT_HOST://localhost:29092
KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1
KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR=1
KAFKA_TRANSACTION_STATE_LOG_MIN_ISR=1
KAFKA_AUTO_CREATE_TOPICS_ENABLE=true

# ---------- JWT (REQUIRED) ----------
# Generate with: openssl rand -base64 32
JWT_SIGNING_KEY=<generate-a-32-byte-base64-key>

# ---------- Vote encryption (REQUIRED, must match) ----------
# Generate with: openssl rand -base64 32
BALLOT_AES_KEY=<generate-a-32-byte-base64-key>
TALLY_AES_KEY=<same-value-as-BALLOT_AES_KEY>

# ---------- Service ports ----------
IDENTITY_PORT=8082
AUTH_PORT=8083
ELECTION_PORT=8084
CANDIDATE_PORT=8085
VOTER_PORT=8086
BALLOT_PORT=8087
TALLY_PORT=8088
LIVE_RESULTS_PORT=8089
NOTIFICATION_PORT=8090
AUDIT_PORT=8091
GATEWAY_PORT=8080

# ---------- Per-service DB URLs ----------
IDENTITY_DB_URL=jdbc:postgresql://postgres:5432/identity
AUTH_DB_URL=jdbc:postgresql://postgres:5432/auth
ELECTION_DB_URL=jdbc:postgresql://postgres:5432/election
CANDIDATE_DB_URL=jdbc:postgresql://postgres:5432/candidate
VOTER_DB_URL=jdbc:postgresql://postgres:5432/voter
BALLOT_DB_URL=jdbc:postgresql://postgres:5432/ballot
TALLY_DB_URL=jdbc:postgresql://postgres:5432/tally
NOTIFICATION_DB_URL=jdbc:postgresql://postgres:5432/notification
AUDIT_DB_URL=jdbc:postgresql://postgres:5432/audit

# ---------- Per-service DB credentials ----------
IDENTITY_DB_USER=postgres
IDENTITY_DB_PASSWORD=<same-as-POSTGRES_PASSWORD>
AUTH_DB_USER=postgres
AUTH_DB_PASSWORD=<same-as-POSTGRES_PASSWORD>
ELECTION_DB_USER=postgres
ELECTION_DB_PASSWORD=<same-as-POSTGRES_PASSWORD>
CANDIDATE_DB_USER=postgres
CANDIDATE_DB_PASSWORD=<same-as-POSTGRES_PASSWORD>
VOTER_DB_USER=postgres
VOTER_DB_PASSWORD=<same-as-POSTGRES_PASSWORD>
BALLOT_DB_USER=postgres
BALLOT_DB_PASSWORD=<same-as-POSTGRES_PASSWORD>
TALLY_DB_USER=postgres
TALLY_DB_PASSWORD=<same-as-POSTGRES_PASSWORD>
NOTIFICATION_DB_USER=postgres
NOTIFICATION_DB_PASSWORD=<same-as-POSTGRES_PASSWORD>
AUDIT_DB_USER=postgres
AUDIT_DB_PASSWORD=<same-as-POSTGRES_PASSWORD>

# ---------- Service-to-service URLs ----------
IDENTITY_SERVICE_URL=http://identity-service:8082
AUTH_SERVICE_URL=http://auth-service:8083
ELECTION_SERVICE_URL=http://election-service:8084
CANDIDATE_SERVICE_URL=http://candidate-service:8085
VOTER_SERVICE_URL=http://voter-service:8086
BALLOT_SERVICE_URL=http://ballot-service:8087
TALLY_SERVICE_URL=http://tally-service:8088
LIVE_RESULTS_SERVICE_URL=http://live-results-service:8089
NOTIFICATION_SERVICE_URL=http://notification-service:8090
AUDIT_SERVICE_URL=http://audit-service:8091

# ---------- Email (Brevo) ----------
BREVO_SMTP_HOST=smtp-relay.brevo.com
BREVO_SMTP_PORT=587
BREVO_SMTP_USERNAME=<your-brevo-account-email>
BREVO_SMTP_PASSWORD=<your-brevo-smtp-key>

# ---------- Profiles ----------
# 'dev' enables Swagger; 'docker' is production-like
SPRING_PROFILES_ACTIVE=dev
```

## What to check before moving to production

| Item | Current (dev) | Production |
|---|---|---|
| `POSTGRES_PASSWORD` | Same password for all DBs | Unique per-service password |
| `POSTGRES_USER` | `postgres` superuser | Per-service least-privilege user |
| `JWT_SIGNING_KEY` | Dev placeholder | Managed secret + rotation plan |
| `BALLOT_AES_KEY` / `TALLY_AES_KEY` | Same key, plaintext in `.env` | KMS or vault; consider asymmetric encryption |
| `SPRING_PROFILES_ACTIVE` | `dev` | `docker` (Swagger off) |
| Kafka | No auth, plaintext | SASL/SCRAM or mTLS |
| Redis | No auth | Password or ACLs |
| Postgres | Port `5432` exposed to host | Internal network only |
| Email | Brevo free tier | Brevo paid or alternative; DPA signed |

The system is not production-ready with the dev `.env`. The table above is the checklist for what to change. This is documented in `docs/security-threat-model.md` and `docs/voting-integrity-limitations.md`.
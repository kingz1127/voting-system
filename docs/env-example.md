# Environment Variables Reference

This document explains the environment variables used by `backend/.env.example` and how to configure them for local development.

## 1. Set up the environment

From the repository root:

```bash
cp backend/.env.example backend/.env
```

Edit `backend/.env` and replace all required placeholders with valid values.

- `backend/.env` contains local configuration and secrets and must be gitignored.
- `backend/.env.example` is the committed template. It must not contain real secrets.

## 2. Generate secrets

Generate secrets using a cryptographically secure random source:

```bash
openssl rand -base64 32
```

Run the command separately for every independent secret. Never reuse secrets across unrelated purposes or environments.

Never commit real secrets or paste them into chat messages, issue trackers, pull requests, or documentation.

## 3. Required variables

The application may fail to start or operate correctly if required variables are missing.

| Variable | Purpose | If missing or incorrect |
|---|---|---|
| `JWT_SIGNING_KEY` | Signs access tokens | Authentication may refuse to start outside the development profile |
| `AUTH_INTERNAL_SERVICE_TOKEN` | Authenticates requests to protected `/internal/**` endpoints | Internal requests should fail closed with an authentication error |
| `IDENTITY_SERVICE_TOKEN` | Authenticates authorized internal identity-service calls, if required by the implementation | Internal identity calls may fail |
| `BALLOT_AES_KEY` | Encrypts ballots | Ballot encryption and vote casting may fail |
| `TALLY_AES_KEY` | Decrypts ballots for tallying | Tallying may fail if the key does not match |
| `POSTGRES_PASSWORD` | PostgreSQL authentication | Database connections may fail |
| `*_DB_PASSWORD` | Per-service database authentication, where configured | The affected service may fail to connect |

### Ballot and tally encryption keys

The current documented implementation uses the same key for ballot encryption and tally decryption. Therefore, `BALLOT_AES_KEY` and `TALLY_AES_KEY` must be byte-identical.

Generate the key once and copy the same value into both variables. If the values differ, the tally service may be unable to decrypt ballots.

**Security note:** Sharing a key between services is a documented security limitation. A future design should consider managed key distribution, restricted access, and key rotation.

## 4. Optional variables: Email through Brevo

See [`brevo-setup.md`](brevo-setup.md) for the full SMTP configuration walkthrough.

| Variable | Default | Purpose |
|---|---|---|
| `BREVO_SMTP_HOST` | `smtp-relay.brevo.com` | Brevo SMTP server |
| `BREVO_SMTP_PORT` | `587` | SMTP submission port |
| `BREVO_SMTP_USERNAME` | Empty | Brevo SMTP username |
| `BREVO_SMTP_PASSWORD` | Empty | Brevo SMTP key, not the account password |
| `EMAIL_FROM` | Empty | Sender address verified with Brevo |
| `EMAIL_FROM_NAME` | `Nigerian Voting System (Demo)` | Display name for outgoing email |
| `EMAIL_REPLY_TO` | Same as `EMAIL_FROM`, if configured | Reply-to address |
| `EMAIL_SUPPORT_ADDRESS` | Same as `EMAIL_FROM`, if configured | Support address shown in email footers |
| `FRONTEND_BASE_URL` | `http://localhost:3000` | Base URL for frontend verification links |
| `EMAIL_PROVIDER` | `smtp` in the documented configuration | Email provider selection |

Without valid SMTP configuration, real email delivery will not work.

### Logging provider

Set:

```dotenv
EMAIL_PROVIDER=logging
```

This selects the logging/no-op provider when supported by the application configuration. No real email is sent.

The notification service's logging provider should log only a redacted summary, such as the masked recipient, subject, and body length. It should not log the full email body or OTP.

For local OTP debugging, the originating service may support development-only OTP logging through its `dev` profile. Confirm this behavior in the identity-service and auth-service configuration.

**Never enable OTP logging in production.**

## 5. Super Admin bootstrap

| Variable | Purpose |
|---|---|
| `SUPER_ADMIN_BOOTSTRAP_PASSWORD` | Initial Super Admin password |
| `SUPER_ADMIN_EMAIL` | Initial Super Admin email address |

According to the intended bootstrap design, the application creates a Super Admin when both values are configured and no Super Admin already exists.

After the account has been created, these variables can be removed if the seeder reads them only during initial bootstrap.

Verify this behavior against the actual seeder implementation before relying on it. Do not assume the variables are supported merely because they appear in this document.

Use a strong, unique initial password and follow the project's password-change and credential-rotation procedures.

## 6. Development conveniences

| Variable | Purpose |
|---|---|
| `SPRING_PROFILES_ACTIVE` | Selects Spring profiles. Docker Compose commonly uses `docker`; adding `dev` may enable development-only behavior |
| `KAFKA_AUTO_CREATE_TOPICS_ENABLE` | Controls Kafka topic auto-creation where configured. Development may enable it; production should provision topics explicitly |
| `COMPOSE_PROJECT_NAME` | Sets the Docker Compose project name; the documented default is `votingapp` |

Profile names and defaults must match the actual Spring Boot and Docker Compose configuration.

Do not enable development profiles in a production deployment.

## 7. Minimum local configuration without email

The following is an illustrative configuration for a local Docker Compose environment. Replace placeholders with actual generated values, and include every database variable required by your Compose file.

```dotenv
POSTGRES_USER=postgres
POSTGRES_PASSWORD=CHANGE_ME

REDIS_HOST=redis
REDIS_PORT=6379

KAFKA_BOOTSTRAP_SERVERS=kafka:9092

JWT_SIGNING_KEY=CHANGE_ME
AUTH_INTERNAL_SERVICE_TOKEN=CHANGE_ME
IDENTITY_SERVICE_TOKEN=CHANGE_ME

BALLOT_AES_KEY=CHANGE_ME
TALLY_AES_KEY=CHANGE_ME

EMAIL_PROVIDER=logging
SPRING_PROFILES_ACTIVE=docker,dev
```

Replace `TALLY_AES_KEY=CHANGE_ME` with the exact same generated value used for `BALLOT_AES_KEY` if the current implementation requires the shared key.

Add the exact per-service database password variables required by `docker-compose.yml`. Do not assume that every other setting has a safe default without checking the configuration files.

## 8. Verify that `.env` is gitignored

From the repository root, run:

```bash
git check-ignore backend/.env
```

If Git prints the path, the file is ignored by the current ignore rules.

If nothing is printed, check `.gitignore` and the file's Git tracking status.

If the file is tracked, remove it from the index without deleting your local copy:

```bash
git rm --cached backend/.env
```

Then commit the ignore-rule correction.

**Important:** If real secrets have already been committed, removing the file from the index is not sufficient. Rotate the exposed credentials and follow the repository's secret-exposure response procedure.

## 9. Troubleshooting

| Problem | What to check |
|---|---|
| Authentication service fails to start | Check `JWT_SIGNING_KEY`, profile configuration, and startup logs |
| Internal endpoint returns `401` | Confirm the caller and receiver use the expected internal service token |
| Database connection fails | Verify PostgreSQL availability, database credentials, service-specific variables, and container networking |
| Ballot encryption fails | Confirm the ballot key is present and correctly formatted |
| Tally cannot decrypt ballots | Confirm the tally key matches the encryption key and the configured algorithm |
| No verification email arrives | Check `EMAIL_PROVIDER`, Brevo SMTP credentials, sender verification, notification-service logs, and Brevo delivery status |
| OTP is not visible in logs | Check the originating service's development configuration. Do not log OTPs in production |
| Kafka-related errors occur | Check the broker address, container networking, topic configuration, and service logs |

## 10. Related documentation

- [`brevo-setup.md`](brevo-setup.md) — Brevo SMTP setup and email troubleshooting
- [`identity-email-verification.md`](identity-email-verification.md) — Identity email verification workflow
- [`auth-service-security.md`](auth-service-security.md) — Authentication and security behavior

## Security reminder

This project is a personal educational and portfolio project, not an official Nigerian election system.

Never commit `.env` files or real credentials. Restrict production secrets to the services that require them, use separate secrets across environments, and rotate exposed credentials immediately.

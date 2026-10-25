# Identity Email Verification

This document describes the email verification lifecycle for App Identity Numbers in the Nigerian Political Voting System.

## Status

As of PR 2 — Identity-Service Email Verification — `identity-service` has the following documented behaviour:

- A `PENDING_EMAIL_VERIFICATION` state for all new registrations.
- An `EMAIL_VERIFIED` state entered after the user submits a correct six-digit OTP.
- A separate `POST /identity/verify-email` endpoint for submitting the OTP.
- A rate-limited `POST /identity/{id}/resend-verification` endpoint for requesting a new OTP.
- Duplicate prevention at the database level: unique email and unique normalized name plus date of birth.
- A hard gate: `POST /identity/verify` returns `EMAIL_NOT_VERIFIED` for any identity that has not confirmed its email address.
- An `IdentityIssuedEvent` published to Kafka topic `identity.issued` after successful email verification, triggering downstream voter onboarding.

These are the documented PR 2 capabilities. Run the tests and verify the implementation before treating them as independently confirmed.

## Why email verification is separate from identity verification

These are two distinct processes, and the code, schema, and workflow are designed to keep them separate.

| Process | Confirms | Managed by | Result |
|---|---|---|---|
| Email verification | The user can receive email at the registered address | `identity-service` | `EMAIL_VERIFIED` |
| Identity verification | The person's registered details can be reviewed for identity approval | `voter-service` (see `docs/voter-verification.md`) | `APPROVED` or `REJECTED` |

Successful email verification does **not** mean the person's identity has been verified. It only confirms control of the registered email address.

The product requirements explicitly require this separation: a successful email verification must not automatically mean that the person's identity has been verified.

The reverse direction is also enforced: an identity that has not verified its email cannot proceed to voter registration. `POST /identity/verify` returns `EMAIL_NOT_VERIFIED` for such identities, which `voter-service` checks before allowing a voter application to advance.

## Lifecycle

```mermaid
flowchart TD
    A["POST /identity/register"] --> B["PENDING_EMAIL_VERIFICATION"]
    B -->|"Correct OTP submitted"| C["POST /identity/verify-email"]
    C --> D["EMAIL_VERIFIED"]
    D -->|"Publish identity.issued"| E["voter-service consumes event"]
    E --> F["Identity review and approval"]
    F --> G["ACTIVE, if approved"]

    B -.-> H["FLAGGED_DUPLICATE or REVOKED"]
    D -.-> H
    G -.-> H
```

`FLAGGED_DUPLICATE` and `REVOKED` may be entered from any state through administrative action. These administrative transitions were not implemented in PR 2 and remain extension points.

The `ACTIVE` state is set by `voter-service` after identity approval, according to the documented workflow. Email verification alone must not activate an identity.

## Registration flow

### `POST /identity/register`

Example request:

```json
{
  "fullName": "Ada Nwosu",
  "dateOfBirth": "1990-05-10",
  "stateOfOrigin": "LAGOS",
  "lgaOfOrigin": "Ikeja",
  "stateOfResidence": "LAGOS",
  "email": "ada@example.com",
  "selfieRef": "selfie://..."
}
```

Example response — `201 Created`:

```json
{
  "id": "8a3f...",
  "appIdentityNumber": "AIN-ABCDE12345",
  "status": "PENDING_EMAIL_VERIFICATION",
  "issuedAt": "2027-01-01T00:00:00Z"
}
```

### Documented processing sequence

The registration workflow is intended to perform the following operations:

1. **Age gate:** validate age on the server using `AgeValidator`. The year-of-birth heuristic from the original product document was rejected; see the `AgeValidator.java` Javadoc for the rationale.
2. **Duplicate checks:** check the email address and normalized full name plus date of birth.
3. **Insert identity:** create the identity row with status `PENDING_EMAIL_VERIFICATION`.
4. **Issue App Identity Number:** generate and store the application-specific identifier.
5. **Create verification token:** insert an `email_verification_token` row containing only the SHA-256 hash of the six-digit OTP. The plaintext OTP is not persisted in this table.
6. **Publish notification request:** publish a `notification.requested` Kafka event containing the plaintext OTP in `templateData`.

The documented design treats these operations as one transactional registration workflow. If notification publication fails, the registration transaction should fail so that the earlier database changes roll back.

**Reliability caveat:** a database transaction cannot by itself make a Kafka publish and a database commit atomic. Unless the implementation uses a suitable coordinated transaction or an outbox, failure windows may remain. A transactional outbox for guaranteed publication is deferred to Scope C; see `docs/notification-reliability.md`.

## Email verification

### `POST /identity/verify-email`

Example request:

```json
{
  "appIdentityNumber": "AIN-ABCDE12345",
  "otp": "123456"
}
```

Example response — `200 OK`:

```json
{
  "identityId": "8a3f...",
  "appIdentityNumber": "AIN-ABCDE12345",
  "status": "EMAIL_VERIFIED",
  "emailVerifiedAt": "2027-01-01T00:15:00Z"
}
```

### Behaviour

- **Correct OTP:** consume the token by setting `consumed_at`, change the identity status to `EMAIL_VERIFIED`, and publish `identity.issued` to Kafka.
- **Already verified:** a second submission returns `409 Conflict` through `IdentityNotPendingException`. This is deliberate: re-verifying an already-verified identity is treated as a state violation, not a silent no-op.
- **Wrong OTP:** increment both the token's attempt counter and the identity's `email_verification_attempts`, then throw `OtpInvalidException` with HTTP `400`.
- **Fifth wrong attempt:** consume the token and throw `OtpAttemptsExceededException` with HTTP `429`. The user must request a new OTP.
- **Expired token:** consume the token and throw `OtpExpiredException` with HTTP `400`. The user must request a new OTP.

Clients should display safe, actionable messages without exposing internal exceptions or sensitive identity information.

## Resend flow

### `POST /identity/{id}/resend-verification`

This endpoint requests a replacement verification code. It has no request body.

Example response — `202 Accepted`:

```json
{
  "message": "If the identity exists and is pending email verification, a new code has been sent."
}
```

### Anti-enumeration behaviour

The endpoint is designed to always return `202 Accepted`, including when the identity:

- Does not exist.
- Has been revoked.
- Has already verified its email.

This is intended to prevent an attacker probing identity IDs from distinguishing valid identities from invalid ones based on the response.

The response text must not be interpreted as proof that an email was actually sent. Delivery can still fail.

### Rate limiting

The documented limit is **three resends per identity per hour**. A fourth eligible resend returns `429 Too Many Requests`.

The rate limit applies only to identities that would actually receive an email. For nonexistent or otherwise ineligible identities, the endpoint returns the generic `202` response before exposing a rate-limit outcome. This is intended to avoid leaking identity validity through different rate-limit responses.

Rate limiting should be enforced server-side and tested under concurrent requests. Consider additional IP-based and abuse-prevention controls where appropriate.

### OTP replacement

Each successful resend is intended to:

1. Consume the previous unconsumed verification token.
2. Generate a replacement OTP.
3. Store only the replacement OTP's SHA-256 hash in the token table.
4. Publish the notification request for the new OTP.

A partial unique index enforces the rule that only one unconsumed token exists per identity at a time.

## Duplicate prevention

Two database constraints enforce uniqueness in the documented schema.

| Constraint | Rule |
|---|---|
| `uk_identity_email` | Email must be unique across `identity_registration` rows |
| `uk_identity_name_dob` | `(LOWER(TRIM(full_name)), date_of_birth)` must be unique |

Both are enforced in `V2__add_email_verification.sql`.

The service layer also checks both conditions before insertion and throws `IllegalArgumentException` with a generic message indicating that a registration with the email or name and date of birth already exists.

A generic message is important: it avoids revealing which specific constraint was violated, limiting the information available to someone probing for a target's registration details.

### Migration behaviour

The migration is designed to fail if existing rows violate the new uniqueness constraints. This is intentional. Silently deleting or merging duplicate identities during a migration could cause data loss.

If a disposable development database contains duplicates from earlier testing, inspect and resolve them before running V2.

**Before running cleanup SQL:**
- Back up the database.
- Review each duplicate group and decide which record, if any, should be retained.
- Confirm that no dependent records will be orphaned or lost.
- Run cleanup only against the intended development database.
- Do not automatically apply the sample deletion statements to production or valuable data.

Find duplicate normalized names and dates of birth:

```sql
SELECT LOWER(TRIM(full_name)), date_of_birth, COUNT(*)
FROM identity_registration
GROUP BY LOWER(TRIM(full_name)), date_of_birth
HAVING COUNT(*) > 1;
```

Find duplicate email addresses:

```sql
SELECT email, COUNT(*)
FROM identity_registration
GROUP BY email
HAVING COUNT(*) > 1;
```

The following example deletes duplicate normalized name/date-of-birth records, retaining the earliest `created_at` row in each group:

```sql
DELETE FROM identity_registration
WHERE id IN (
    SELECT id
    FROM (
        SELECT id,
               ROW_NUMBER() OVER (
                   PARTITION BY LOWER(TRIM(full_name)), date_of_birth
                   ORDER BY created_at
               ) AS rn
        FROM identity_registration
    ) sub
    WHERE rn > 1
);
```

The following example does the same for duplicate email addresses:

```sql
DELETE FROM identity_registration
WHERE id IN (
    SELECT id
    FROM (
        SELECT id,
               ROW_NUMBER() OVER (
                   PARTITION BY email
                   ORDER BY created_at
               ) AS rn
        FROM identity_registration
    ) sub
    WHERE rn > 1
);
```

These are destructive examples, not an automatic migration step. Review the affected rows first. The examples assume that `created_at` exists and that the database uses the expected schema. Also confirm that email uniqueness uses the same normalization rules as the application and database constraint.

## Why the OTP is not in logs

The plaintext OTP is generated in `EmailVerificationServiceImpl`.

According to the documented implementation, it appears in these places:

1. The `email_verification_token` table stores only the SHA-256 hash.
2. The `notification.requested` event's `templateData` map contains the plaintext OTP.

The event body is not intended to be logged by `identity-service`. The `notification-service` consumer is intended to log only the request ID, type, channel, and a redacted recipient. The rendered template is passed to the email provider and discarded.

### Development-only OTP logging

In the `dev` profile, or when `app.identity.email-verification.dev-log-otp=true`, the plaintext OTP can be written to the identity-service log in this format:

```text
*** DEV OTP for identity {id}: {otp} ***
```

This is intended for development when `EMAIL_PROVIDER=logging` is configured and no email actually leaves the JVM.

This mirrors the existing `auth-service.OtpServiceImpl` behaviour.

**Never enable OTP logging in a shared, staging, or production environment.** Logs may be exported, retained, or accessible to people who should not be able to retrieve verification codes.

## Known limitation — Scope C

The plaintext OTP travels through Kafka in `NotificationRequestedEvent.templateData`.

Kafka retains messages for its configured retention period, which is documented here as seven days by default. Actual retention depends on the broker's topic configuration.

This means a plaintext OTP may remain in Kafka's stored message data after issuance. An attacker who gains access to the relevant Kafka log files or message data could retrieve recently issued verification codes.

This is a documented Scope B limitation, not a recommended production design.

### Planned Scope C fix: OTP by reference

The proposed fix is to replace the plaintext OTP in `templateData` with a `verificationRef` UUID.

The notification service would then call identity-service using `X-Service-Token` to retrieve the OTP at send time. Kafka would carry only the reference rather than the plaintext OTP.

This change is tracked in `docs/notification-reliability.md` under **Scope C — OTP by reference**.

The callback design will need careful controls, including service authentication, reference expiry, access restrictions, and protection against repeated retrieval. The OTP must never be exposed through public endpoints or ordinary logs.

## Interaction with voter-service

Once email is verified, the identity status becomes `EMAIL_VERIFIED` and the `identity.issued` event is published.

According to the documented workflow, `voter-service` consumes the event and:

1. Calls `POST /identity/verify` (an internal endpoint requiring `X-Service-Token`) to verify the identity record.
2. Receives a `MANUAL_REVIEW` decision because facial verification has not been implemented; see `IdentityVerificationDecision`.
3. Routes the voter application to the manual verification queue.

A voter application cannot begin before email verification. `POST /identity/verify` returns `EMAIL_NOT_VERIFIED` for an identity whose status is `PENDING_EMAIL_VERIFICATION`. Voter-service treats that response as a hard stop.

Email verification does not bypass the subsequent identity review and approval process.

## Testing

### Unit tests

`EmailVerificationServiceImplTest` contains six documented test cases covering:

- Valid OTP.
- Wrong OTP.
- Attempts exceeded.
- Expired token.
- Non-pending identity.
- Unknown identity.

### Integration tests

`IdentityEmailVerificationIntegrationTest` exercises the HTTP flow with Testcontainers PostgreSQL and Embedded Kafka.

The documented coverage includes:

- Registration and OTP arrival.
- OTP verification and the resulting email-verified status.
- The `POST /identity/verify` gate before and after email verification.
- Duplicate registration rejection.
- Resend rate limiting.

These test descriptions reflect the supplied project documentation. Run the tests to confirm the current implementation and test results.

### Run tests

From `backend/`:

```bash
mvn -pl identity-service -am test
```

### Manual verification

Prerequisites:
- Docker Compose stack running.
- Identity and notification services running.
- Brevo configured for real delivery, or the development-only logging provider enabled.
- A synthetic test identity and a test email address you control.

See `docs/brevo-setup.md` for SMTP configuration.

#### 1. Register

```bash
curl -X POST http://localhost:8080/identity/register \
  -H "Content-Type: application/json" \
  -d '{
    "fullName": "Test Person",
    "dateOfBirth": "1990-05-10",
    "stateOfOrigin": "LAGOS",
    "lgaOfOrigin": "Ikeja",
    "stateOfResidence": "LAGOS",
    "email": "test.person@your-verified-domain.com",
    "selfieRef": "selfie://test"
  }'
```

Expected response shape:

```json
{
  "id": "...",
  "appIdentityNumber": "AIN-...",
  "status": "PENDING_EMAIL_VERIFICATION"
}
```

#### 2. Retrieve the OTP

With real email delivery, check the recipient's inbox and spam folder.

If running in development with `EMAIL_PROVIDER=logging` and development OTP logging explicitly enabled, inspect identity-service logs:

```bash
docker compose logs identity-service | grep "DEV OTP"
```

PowerShell alternative:

```powershell
docker compose logs identity-service | Select-String "DEV OTP"
```

Do not enable this logging outside a local development environment.

#### 3. Verify the email

Replace the sample App Identity Number and OTP with the values from the registration response and email:

```bash
curl -X POST http://localhost:8080/identity/verify-email \
  -H "Content-Type: application/json" \
  -d '{"appIdentityNumber":"AIN-...", "otp":"123456"}'
```

Expected response shape:

```json
{
  "identityId": "...",
  "appIdentityNumber": "AIN-...",
  "status": "EMAIL_VERIFIED",
  "emailVerifiedAt": "..."
}
```

#### 4. Confirm the identity verification gate

Call the internal endpoint directly from the local host:

```bash
curl -X POST http://localhost:8082/identity/verify \
  -H "Content-Type: application/json" \
  -H "X-Service-Token: <token from .env>" \
  -d '{
    "appIdentityNumber": "AIN-...",
    "fullName": "Test Person",
    "selfieRef": "selfie://fresh"
  }'
```

Expected decision before email verification:

```json
{
  "decision": "EMAIL_NOT_VERIFIED"
}
```

Expected decision after email verification, according to the documented current behaviour:

```json
{
  "decision": "MANUAL_REVIEW",
  "nameMatch": true
}
```

The exact response may contain additional fields. Use only synthetic data. Do not expose internal service ports or service tokens to untrusted networks.

## Troubleshooting

| Symptom | Likely cause | Suggested action |
|---|---|---|
| Registration returns `400` with "A registration with this email already exists" | Duplicate email | Use a different test email or inspect the existing test record before deleting anything |
| Registration returns `400` with "A registration with this name and date of birth already exists" | Duplicate normalized name and date of birth | Review the existing record or use different synthetic test details |
| Registration succeeds but the OTP email never arrives | SMTP configuration, sender verification, notification dispatch, or provider failure | Check notification-service logs, the `emailProvider` health indicator, and `docs/brevo-setup.md` |
| `/identity/verify-email` returns `400` with "No active verification code" | Token expired or consumed by a previous attempt | Request a new code using `POST /identity/{id}/resend-verification` |
| `/identity/verify-email` returns `429` | Five wrong attempts on the token, or another applicable rate limit | Request a new code if eligible and follow the cooldown or rate-limit response |
| `/identity/verify` returns `EMAIL_NOT_VERIFIED` | Email verification has not completed successfully | Complete the `verify-email` flow first |
| Migration V2 fails with "could not create unique index" | Existing duplicate rows violate a uniqueness constraint | Back up the development database, inspect duplicate groups, and resolve them carefully before retrying |

Do not repeatedly retry a failed migration or delete records without first identifying the constraint violation and checking whether dependent records exist.

## References

- Prompt §4 — Email verification requirements.
- `EmailVerificationServiceImpl.java` — email verification implementation.
- `V2__add_email_verification.sql` — schema migration.
- `docs/brevo-setup.md` — configuring the notification service for real delivery.
- `docs/notification-reliability.md` — Scope C, transactional outbox, and OTP-by-reference design.
- `docs/voter-verification.md` — downstream identity review and voter verification, if present in the repository.

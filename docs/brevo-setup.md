# Brevo SMTP Setup for Notification Service

This document explains how to configure the `notification-service` to send real email through Brevo. It replaces the previous README section, which described a workflow that could not work because the SMTP provider had not been implemented.

## Status

The following capabilities are implemented, as described by this document:

- A real `SmtpEmailProvider`, compatible with Brevo and other STARTTLS SMTP relays.
- An `EmailProviderHealthIndicator` that checks SMTP connectivity and reports its status through `/actuator/health`.
- Kafka-based retries using `ExponentialBackOffWithMaxRetries`, with a dead-letter topic named `<topic>.DLT`.
- Plaintext and HTML templates for all notification types.

> **Important:** Verify these capabilities against the current source code and deployed configuration before treating them as confirmed implementation facts.

## One-time Brevo Setup

1. Create a Brevo account at [https://www.brevo.com/](https://www.brevo.com/).
2. Navigate to **SMTP & API → SMTP**.
3. Obtain the following SMTP credentials:
    - **Server:** `smtp-relay.brevo.com`
    - **Port:** `587`
    - **Login:** The SMTP login displayed in your Brevo account.
    - **SMTP key:** A dedicated SMTP credential, not your Brevo account password.
4. Navigate to **Senders & IPs** and add and verify a sender address, such as `no-reply@your-domain.com`.
5. Complete any sender or domain verification requirements shown by Brevo.

**Sender verification is essential.** An unverified or unauthorized sender may cause messages to be rejected. The exact SMTP error depends on the account and sender configuration.

## Environment Variables

Add the following configuration to `backend/.env`:

```dotenv
BREVO_SMTP_HOST=smtp-relay.brevo.com
BREVO_SMTP_PORT=587
BREVO_SMTP_USERNAME=your-brevo-smtp-login
BREVO_SMTP_PASSWORD=your-brevo-smtp-key

EMAIL_FROM=no-reply@your-verified-domain.com
EMAIL_FROM_NAME=Nigerian Voting System (Demo)
EMAIL_REPLY_TO=support@your-verified-domain.com
EMAIL_SUPPORT_ADDRESS=support@your-verified-domain.com

FRONTEND_BASE_URL=http://localhost:3000
```

Replace all example values with your actual configuration. The sender and reply-to addresses should be valid for your intended use.

`EMAIL_PROVIDER` defaults to `smtp`. You do not need to set it explicitly unless you want to override the default.

### Security notes

- Never commit `backend/.env` or SMTP credentials to Git.
- Do not paste SMTP keys into logs, screenshots, issue trackers, or public repositories.
- If a credential is exposed, revoke or rotate it immediately.
- Use an appropriate secrets-management solution for deployments beyond local development.
- `FRONTEND_BASE_URL` is suitable for local development; configure the correct HTTPS URL for any deployed environment.

## Verifying the Setup

### 1. Start the notification service

From the directory containing your Compose configuration, run:

```bash
docker compose up -d --no-build notification-service
```

**Note:** `--no-build` uses the existing image. If you have changed the application code and need those changes included, rebuild the image before starting the service.

Ensure the service receives the expected environment variables through the Compose configuration.

### 2. Check the health endpoint

If the service exposes port `8090` on your host, run:

```bash
curl -s http://localhost:8090/actuator/health | jq '.components.emailProvider'
```

Expected output when the health indicator is configured and the SMTP connectivity check succeeds:

```json
{
  "status": "UP",
  "details": {
    "provider": "smtp",
    "host": "smtp-relay.brevo.com",
    "port": 587,
    "sender": "no-reply@your-verified-domain.com"
  }
}
```

The exact response depends on the health indicator implementation and Actuator configuration. The example above assumes the component is exposed as `emailProvider`.

If the status is `DOWN`, check:

- `BREVO_SMTP_USERNAME` and `BREVO_SMTP_PASSWORD` are correct.
- The SMTP key is active and valid.
- Outbound port `587` is permitted by your network or firewall.
- The SMTP host and port are correct.
- The sender configuration is valid.
- The application has loaded the latest environment variables.

A successful health check proves only what the health indicator actually tests. It does not prove that an email reaches the recipient's inbox.

### 3. Send a test notification

The simplest end-to-end test is to trigger a real application flow that produces a notification. For example, register a new identity through `/identity/register`.

Use a test email address you control:

```bash
curl -X POST http://localhost:8080/identity/register \
  -H "Content-Type: application/json" \
  -d '{
    "fullName": "Brevo Test",
    "dateOfBirth": "1990-01-01",
    "stateOfOrigin": "LAGOS",
    "lgaOfOrigin": "Ikeja",
    "stateOfResidence": "LAGOS",
    "email": "your-test-email@example.com",
    "selfieRef": "test-selfie"
  }'
```

**Important:** This request assumes that the route, payload fields, and validation rules match your actual identity-service API. Use the current API reference or Swagger UI to confirm them. Do not use fabricated identity data in a real registration workflow.

If registration succeeds and publishes the expected event, the notification service should process the event and attempt to send the corresponding email, provided the event consumer and notification integration are configured correctly.

#### Check the notification service logs

```bash
docker compose logs notification-service --tail 50
```

Search the output for a message similar to:

```text
SMTP send accepted: to=y***@example.com subject=Your App Identity Number
```

The exact log message depends on the implementation. If the expected message does not appear, inspect the full relevant logs for event-consumer errors, configuration issues, or SMTP failures.

#### Check the notification log table

If the PostgreSQL container is named `votingapp-postgres`, the database is named `notification`, and the table has the documented columns, run:

```bash
docker exec votingapp-postgres \
  psql -U postgres -d notification \
  -c "SELECT id, recipient, type, status, attempt_count, sent_at FROM notification_log ORDER BY created_at DESC LIMIT 5;"
```

Adjust the container name, database, credentials, or column names to match your actual deployment.

The expected successful status is:

```text
ACCEPTED_BY_PROVIDER
```

This means the SMTP provider accepted the message for processing. It does **not** prove that the message was delivered to the recipient's inbox.

To confirm receipt, check the destination inbox and spam folder, and consult Brevo's available message activity or delivery information.

### 4. Test the failure path safely

Perform this test only in a local development environment or an isolated test deployment. Do not deliberately break SMTP credentials on a live service.

1. Record the current configuration and ensure you can restore it.
2. Temporarily set an invalid SMTP password in the local environment.
3. Recreate the notification service so it receives the changed configuration:

   ```bash
   docker compose up -d --force-recreate notification-service
   ```

4. Trigger a test notification and observe the logs, Kafka retry behavior, and notification database record.
5. Restore the correct credential and recreate the service again.

The expected failure behavior, **if it matches the configured retry policy and exception classification**, is:

- The notification fails to authenticate with the SMTP provider.
- The Kafka consumer retries according to its configured backoff and retry count.
- After retries are exhausted, the failed event is routed to the appropriate dead-letter topic, such as `notification.requested.DLT`.
- The health indicator reports `DOWN` if its SMTP check detects the failure.
- The notification log records the failure according to the application's error-handling implementation.

Verify the actual retry count, topic name, and database status against the current code and Kafka configuration. In particular, do not assume that a bad password will necessarily produce `failure_category = PERMANENT` or `status = FAILED` unless those classifications are implemented for that exception path.

A dead-letter event may require manual inspection or replay. Do not replay it blindly: confirm that the operation is safe to retry and will not generate duplicate notifications.

## Troubleshooting

| Error or symptom | Possible cause | Recommended fix |
|---|---|---|
| `535 5.7.8 Authentication failed` | Incorrect SMTP login or key, revoked credential, or account configuration issue | Verify the SMTP login and key in Brevo. Rotate the credential if necessary. |
| `553 5.7.1 Sender address rejected` | Sender address is unverified or not authorized | Verify the sender in Brevo's **Senders & IPs** settings and check the account's sender requirements. |
| `Connection refused` | Incorrect host or port, blocked outbound connection, or network issue | Confirm the SMTP host and port and check firewall and network rules. |
| `emailProvider: DOWN` in Actuator | SMTP connectivity or authentication check failed | Inspect the health details and application logs; verify the credentials and connectivity. |
| No email in inbox, but status is `ACCEPTED_BY_PROVIDER` | Provider accepted the message, but inbox delivery has not been confirmed | Check spam, recipient address, and Brevo message activity. Remember that SMTP acceptance is not proof of delivery. |
| No notification log entry | Event was not published, consumed, or persisted, or the database/table configuration differs | Inspect the upstream service, Kafka consumer logs, database connection, and actual schema. |
| Event appears in a dead-letter topic | Retries were exhausted or the event was rejected | Inspect the original error, correct the underlying problem, and use a controlled replay procedure if appropriate. |

## Final Verification Checklist

- [ ] Brevo account and SMTP credentials are configured.
- [ ] Sender address is verified and authorized.
- [ ] SMTP environment variables are loaded by the service.
- [ ] Notification service starts successfully.
- [ ] Email-provider health indicator behaves as expected.
- [ ] A valid application flow generates a notification event.
- [ ] SMTP acceptance is visible in logs or the notification record.
- [ ] A test email is received, or its delivery outcome is checked in Brevo.
- [ ] Failure and retry behavior is verified in an isolated environment.
- [ ] Dead-letter handling is inspected and documented.
- [ ] No SMTP credentials are committed to version control.

**Project scope:** This setup is for the Nigerian Political Voting System portfolio/demo project. Successful SMTP configuration demonstrates email integration; it does not establish production readiness or suitability for official elections.


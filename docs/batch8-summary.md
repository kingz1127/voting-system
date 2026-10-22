# Batch 8 Summary — Live Results, Notification, and Audit

**Date:** October 2026
**Status:** Complete

## What was built

Three final services that complete the backend. All eleven services are now
operational.

### live-results-service (port 8089)

Consumes `tally.updated` events and pushes aggregate results to WebSocket
subscribers, with a REST snapshot fallback. Aggregate counts only — never
individual votes or voter identity.

Endpoints:
- `WS /ws` — STOMP over SockJS
- Subscribe to `/topic/live-results/{electionCycleId}/{officeId}`
- `GET /live-results/{electionCycleId}/{officeId}/snapshot` — REST fallback

Security posture: WebSocket endpoint is public (aggregate results are
public information). Per-ADMIN scope enforcement deferred to Batch 9.

**Results visibility policy:** default is `results-visible-before-close=false`.
During an open election, only a "results will be published when the election
closes" message is broadcast. Per-candidate counts are hidden until the
election status is CLOSED. The flag is set by tally-service when it publishes
the `tally.updated` event, based on a cached lookup of the election status.

### notification-service (port 8090)

Event-driven email and SMS dispatch. Consumes only `notification.requested`.
Never consumes `vote.cast` or `tally.updated` — enforced by a
`TopicSubscriptionTest` in the module that fails the build if a forbidden
subscription is added.

No public REST endpoints. Purely event-driven.

**Providers:**
- `EmailProvider` interface with `LoggingEmailProvider` implementation
  (dev-only; logs recipient and subject, never the body). A real SMTP
  provider is a future addition.
- `SmsProvider` interface with `NoOpSmsProvider` implementation (fails
  closed — logs a warning and throws, so the notification log records
  FAILED). A real SMS provider (Twilio, Africa's Talking) is a future
  addition.

**Database:** `notification_log` table stores only metadata (recipient,
type, channel, status, error, timestamps). The notification body — OTPs,
reset links — is held in memory during dispatch and never persisted.

### audit-service (port 8091)

Append-only audit log. Consumes only `audit.log`. Never consumes `vote.cast`
or `tally.updated` — enforced by a `TopicSubscriptionTest` that fails the
build if a forbidden subscription is added.

Endpoint:
- `GET /audit?actionType=&actorId=&page=&size=` — requires SUPER_ADMIN role.
  Paginated, max page size 100.

**Database:** `audit_log_entry` table. Append-only at the application level
(no update/delete methods on the repository). The production database user
should have INSERT and SELECT only.

**Metadata safety:** the `metadata` field must not contain vote selections,
ballot tokens, individual vote data, plaintext credentials, OTPs, or full
biometric data. Only identifiers and short reason strings.

## Test counts

| Service | Tests |
|---|---|
| votingapp-common | 16 |
| identity-service | 24 |
| auth-service | 100 |
| election-service | 38 |
| candidate-service | 29 |
| voter-service | 45 |
| ballot-service | 34 |
| tally-service | 28 |
| live-results-service | 4 |
| notification-service | 5 |
| audit-service | 6 |
| **Total** | **329** |

## The three topic-subscription security tests

Each of the three new services has a `TopicSubscriptionTest` that scans
every `@KafkaListener` on the classpath and fails the build if any subscribes
to `vote.cast` or `tally.updated`. This enforces the source doc's rule that
"individual vote events are never exposed, including to Admins or Super Admin."

The rule is now a hard build gate. A future change that accidentally adds
such a subscription will be blocked before merge.

## Bugs found and fixed during Batch 8

**1. Tally concurrency bug — `TallyIdempotencyUnderConcurrencyTest`.**

Ten threads processed the same `vote.cast` event; two succeeded instead of
one. That would have double-counted a vote in production. Root cause: Spring
Data's `save()` calls `merge()` on entities with a client-assigned `@Id`,
and merge's SELECT-then-INSERT is not atomic. Two concurrent threads both
passed the SELECT, both INSERTed, and the PK constraint did not fire because
of how Hibernate flushes merge operations.

Fix: replaced `saveAndFlush` with a native
`INSERT ... ON CONFLICT (ballot_token) DO NOTHING` query. Returns 1 if the
row was inserted (this thread won the race), 0 if it already existed (another
thread won). This is the correct PostgreSQL primitive for exactly-once
processing.

**2. `NotificationRequestedEvent` and `AuditLogEvent` missing from `votingapp-common`.**

Both shared event classes were referenced by consumers before being created.
The fix in each case was to create the event class in `votingapp-common`,
rebuild the shared module (`mvn -pl votingapp-common clean install`), and
rebuild the consumer with `-am` to force the shared module to rebuild first.

This pattern has recurred throughout the project (VoteCastEvent rename in
Batch 7, TallyUpdatedEvent in Batch 8.1). The lesson: **shared event
classes must be created and the shared module rebuilt before any consuming
service is compiled.**

**3. Kafka container class incompatibility (Batch 8.1).**

The `org.testcontainers.containers.KafkaContainer` (deprecated) only works
with Confluent 7.4 and earlier. Confluent 7.5+ defaults to KRaft mode,
which the deprecated class cannot detect. Fix: use
`org.testcontainers.kafka.KafkaContainer` with `apache/kafka:3.8.0`.

**4. KafkaTemplate autowiring (Batch 8.1b).**

Spring Boot auto-configures `KafkaTemplate<?, ?>`, not
`KafkaTemplate<Object, Object>` or `KafkaTemplate<String, Object>`. Injecting
a specific generic type fails at startup with `NoSuchBeanDefinitionException`.
Fix: inject `KafkaTemplate<?, ?>` and cast inside the method, or use raw
`KafkaTemplate` in tests.

**5. `auto-offset-reset: latest` caused end-to-end tests to miss events.**

The `EndToEndVotePipelineTest` published an event before the consumer had
assigned its partition. With `latest`, the consumer started at the end of
the partition and skipped the message. Fix: `earliest` (safe because
`processed_ballots` makes replaying a no-op).

**6. Producer serializer missing (Batch 8.1c).**

`live-results-service` had no producer configuration in `application.yml`.
The default `StringSerializer` failed on `TallyUpdatedEvent`. Fix: added
`spring.kafka.producer.value-serializer: JsonSerializer`.

**7. Notification/Audit config indentation (recurring).**

`spring.data`, `spring.jpa`, `spring.flyway`, `spring.kafka` blocks were
placed at the wrong indentation level in some YAML files, silently disabling
those configurations. Fix: verified every block starts at the correct
indentation under `spring:`.

## What is left in the backend

- **Batch 9** — API Gateway: routes, JWT validation, header stripping,
  correlation ID propagation, rate limiting at the edge. Also adds per-ADMIN
  scope enforcement to the downstream services (which have been using
  placeholder `X-User-*` headers up to now).
- **Batch 10** — Docker + Kubernetes: Dockerfiles for every service,
  root docker-compose with all services, K8s manifests, secrets management,
  per-service database users.
- **Batch 11** — Documentation: threat model, architecture decisions,
  testing guide, security limitations, incident response, and the final
  full-reactor test.

## Notes for Batch 9

The API Gateway is where the placeholder security model becomes real:

- Right now, every downstream service trusts `X-User-Id` / `X-User-Role`
  headers without validation. In production, that is unsafe.
- Batch 9 adds JWT validation at the gateway. Downstream services continue
  to trust headers, but the headers are now set by the gateway (which
  strips inbound client headers first).
- Per-ADMIN scope enforcement moves from "deferred" to "implemented" at the
  gateway, where it can see both the admin's JWT and their assigned scopes.
- The gateway also enforces the `/identity/verify` restriction (never expose
  it publicly) and the `/audit` role restriction.

Batch 9 is the point where the security model becomes whole.
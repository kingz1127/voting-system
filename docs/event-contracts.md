# Event Contracts (Kafka)

**Last updated:** Batch 11.1

Every event published on Kafka is a JSON-serialized record defined in `votingapp-common/src/main/java/com/votingapp/common/events/`. Consumers use `JsonDeserializer`; producers use `StringSerializer` on an already-JSON-serialized payload (documented decision — no double serialization).

## Topic naming

Format: `<domain>.<event>` — lowercase, dot-separated.

## Events

### `identity.issued` → `IdentityIssuedEvent`

Produced by: `identity-service`
Consumed by: `voter-service`

Fields:
- `appIdentityNumber` (String) — the issued ID
- `fullName` (String)
- `yearOfBirth` (int)
- `stateOfResidence` (NigerianState)
- `email` (String)
- `issuedAt` (Instant)

**Security note:** Does not contain the selfie reference or biometric data. Does not contain the raw identity details beyond what voter-service needs to pre-fill its form.

---

### `voter.verified` → `VoterVerifiedEvent`

Produced by: `voter-service`
Consumed by: `auth-service` (to trigger account activation), `audit-service`

Fields:
- `voterProfileId` (UUID)
- `appIdentityNumber` (String)
- `approved` (boolean)
- `reason` (String, only if `approved=false`)
- `decidedBy` (UUID, the reviewing admin)
- `decidedAt` (Instant)

**Security note:** Does not contain the voter's jurisdiction details (those stay in voter-service's DB).

---

### `admin.assigned` → `AdminAssignedEvent`

Produced by: `auth-service`
Consumed by: `audit-service`

Fields:
- `adminId` (UUID)
- `assignedBy` (UUID, the Super Admin)
- `scopeType` (String: `OFFICE` or `JURISDICTION`)
- `scopeValue` (String)
- `assignedAt` (Instant)

---

### `election.status-changed` → `ElectionStatusChangedEvent`

Produced by: `election-service`
Consumed by: `ballot-service` (to reject votes after close), `live-results-service` (to unlock results)

Fields:
- `electionCycleId` (UUID)
- `previousStatus` (ElectionStatus)
- `newStatus` (ElectionStatus)
- `reason` (String, only for force-close)
- `changedAt` (Instant)

---

### `candidate.approved` → `CandidateApprovedEvent`

Produced by: `candidate-service`
Consumed by: `ballot-service` (to include in ballots)

Fields:
- `candidateId` (UUID)
- `officeId` (UUID)
- `partyId` (UUID)
- `approvedBy` (UUID)
- `approvedAt` (Instant)

---

### `vote.cast` → `VoteCastEvent`

Produced by: `ballot-service`
Consumed by: `tally-service`

Fields:
- `ballotToken` (UUID, random, unrelated to voter identity)
- `electionCycleId` (UUID)
- `officeId` (UUID)
- `encryptedChoice` (String, base64 AES-256-GCM ciphertext)
- `castAt` (Instant)

**Security note:** This event must never contain voter identity. `VoteCastEventTest` in `votingapp-common` fails the build if any of these fields are added: `voterId`, `deviceId`, `appIdentityNumber`, `userId`, `ipAddress`, `voterEmail`.

---

### `tally.updated` → `TallyUpdatedEvent`

Produced by: `tally-service`
Consumed by: `live-results-service`

Fields:
- `electionCycleId` (UUID)
- `officeId` (UUID)
- `candidateId` (UUID)
- `newCount` (long)
- `previousHash` (String, hex SHA-256)
- `currentHash` (String, hex SHA-256)
- `updatedAt` (Instant)

**Security note:** Aggregate counts only. Never references a vote, a voter, or a ballot token.

---

### `recovery.requested` → `RecoveryRequestedEvent`

Produced by: `auth-service`
Consumed by: `notification-service` (to email the recovery link), `audit-service`

Fields:
- `userId` (UUID)
- `email` (String)
- `recoveryToken` (String, one-time use)
- `requestedAt` (Instant)

**Security note:** The `recoveryToken` is sent only via this event. It is single-use and short-lived.

---

### `notification.requested` → `NotificationRequestedEvent`

Produced by: any service
Consumed by: `notification-service`

Generic payload:
- `type` (NotificationType enum)
- `channel` (NotificationChannel enum — `EMAIL` or `SMS`)
- `recipient` (String)
- `subject` (String, only for email)
- `templateData` (Map<String, String>)
- `requestedAt` (Instant)

**Security note:** The template body is assembled by notification-service from a template + `templateData`. The payload never contains plaintext OTPs, passwords, or vote data — those are substituted by the notification-service from its own secure lookup.

---

### `audit.log` → `AuditLogEvent`

Produced by: any service
Consumed by: `audit-service`

Fields:
- `eventId` (UUID)
- `actorId` (UUID)
- `actorRole` (UserRole)
- `actionType` (AuditActionType)
- `targetId` (UUID, optional)
- `reason` (String, optional)
- `metadata` (Map<String, String>, minimal)
- `occurredAt` (Instant)

**Security note:** `metadata` must not contain vote selections, ballot tokens, plaintext credentials, OTPs, or full biometric data. Enforced by code review; not yet an automated test.

---

## Producer / consumer matrix

| Topic | Producers | Consumers | Ordering | Retention |
|---|---|---|---|---|
| `identity.issued` | identity | voter | per-key | 7d |
| `voter.verified` | voter | auth, audit | per-key | 7d |
| `admin.assigned` | auth | audit | per-key | 30d |
| `election.status-changed` | election | ballot, live-results | per-key | 30d |
| `candidate.approved` | candidate | ballot | per-key | 7d |
| `vote.cast` | ballot | tally | per-key | 30d |
| `tally.updated` | tally | live-results | per-key | 1d |
| `recovery.requested` | auth | notification, audit | per-key | 1d |
| `notification.requested` | any | notification | per-key | 1d |
| `audit.log` | any | audit | per-key | 365d |

---

## Reliability guarantees

- **At-least-once delivery** from all producers. Kafka does not guarantee exactly-once by default.
- **Idempotent consumers** — each consumer is designed so a duplicate delivery is a no-op (via a unique constraint on `processed_ballots` for tally; via event-ID dedup where implemented).
- **Transactional outbox** for `vote.cast` — ballot-service commits the vote and the outbox row in one DB transaction, then a publisher thread polls the outbox. Votes are never lost between commit and publish.
- **Dead-letter handling** — not implemented. A `vote.cast` that fails decryption will be retried indefinitely. Documented limitation.
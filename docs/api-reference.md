# API Reference

**Last updated:** Batch 11.3

Consolidated inventory of every endpoint exposed by the system. For interactive documentation, use the aggregated Swagger UI at `http://localhost:8080/webjars/swagger-ui/index.html` when the stack is running with `spring.profiles.active=dev`.

**This document is a reference, not a tutorial.** For a walkthrough, see `docs/local-development.md`.

## Base URLs

- **Direct service access:** `http://localhost:<port>/<path>` (development only — bypasses the gateway)
- **Through the gateway:** `http://localhost:8080/<path>` (the intended access pattern)
- **Through the gateway with API prefix:** `http://localhost:8080/api/v1/<path>` (planned; not yet wired)

### Path prefix mapping

| Prefix | Service | Port |
|---|---|---:|
| `/identity/**` | identity-service | 8082 |
| `/auth/**`, `/admin/**` | auth-service | 8083 |
| `/elections/**`, `/offices/**`, `/parties/**` | election-service | 8084 |
| `/candidates/**` | candidate-service | 8085 |
| `/voters/**` | voter-service | 8086 |
| `/ballot/**`, `/votes/**` | ballot-service | 8087 |
| `/tally/**` | tally-service | 8088 |
| `/live-results/**` | live-results-service | 8089 |
| `/notifications/**` | notification-service | 8090 |
| `/audit/**` | audit-service | 8091 |

## Authentication

**Only `auth-service` issues JWTs.** Downstream services trust two headers set by the API Gateway:

- `X-User-Id` — UUID of the authenticated user
- `X-User-Role` — `SUPER_ADMIN`, `ADMIN`, or `VOTER`

**Development limitation:** downstream services are exposed directly on their ports. Direct calls can bypass the gateway's JWT validation and allow callers to supply these headers themselves. Do not expose the development stack to the internet or treat client-supplied identity headers as trustworthy. Production access should be restricted to the gateway and authenticated internal service-to-service communication.

Through the gateway, the `Authorization: Bearer <jwt>` header is required for all endpoints except:

- `POST /identity/register`
- `POST /auth/login`, `/auth/refresh`, `/auth/otp/verify`, `/auth/recovery/**`
- `GET /actuator/health`, `GET /actuator/info`
- `GET /live-results/**` (public aggregate results)
- Swagger paths in the `dev` profile (`/v3/api-docs`, `/swagger-ui/**`, `/webjars/**`)

**Blocked by the gateway:** `POST /identity/verify` returns 404 regardless of authentication. It is internal-only and callable only by voter-service using the configured service token.

---

## identity-service (8082)

Owns App Identity Number issuance. It contains no voter or admin account data; those records belong to auth-service and voter-service.

### `POST /identity/register` — public

Submit identity details and receive an App Identity Number by email.

**Request body:**

```json
{
  "fullName": "Adaeze Okonkwo",
  "yearOfBirth": 1990,
  "lgaOfOrigin": "Awka South",
  "stateOfOrigin": "ANAMBRA",
  "stateOfResidence": "LAGOS",
  "email": "adaeze@example.com",
  "selfieRef": "s3://my-bucket/selfie-uuid.jpg"
}
```

**Server-side checks:**

- Age gate: `currentYear - yearOfBirth >= 18`. Otherwise, `400`.
- Duplicate detection on `(fullName, yearOfBirth, selfieRef)`. If a match is found, `409`.
- `email` must have a valid format.

**Response (200):**

```json
{
  "appIdentityNumber": "AIN-2026-A1B2C3D4",
  "issuedAt": "2026-10-25T14:32:00Z"
}
```

**Errors:**

- `400` — invalid input, including age below 18, missing fields, or malformed email
- `409` — duplicate identity detected

### `POST /identity/verify` — internal, blocked by gateway

Called by voter-service to cross-check an App Identity Number against a submitted name and selfie. Requires an `X-Service-Token` header matching `app.internal.service-token`.

**Request body:**

```json
{
  "appIdentityNumber": "AIN-2026-A1B2C3D4",
  "fullName": "Adaeze Okonkwo",
  "selfieRef": "s3://my-bucket/selfie-new-uuid.jpg"
}
```

**Response (200):**

```json
{
  "matchResult": "MANUAL_REVIEW",
  "storedJurisdiction": {
    "state": "LAGOS",
    "lga": "Ikeja",
    "ward": "Ward 5"
  },
  "yearOfBirth": 1990
}
```

`matchResult` values: `NOT_FOUND`, `NAME_MISMATCH`, `MANUAL_REVIEW`.

**Implementation note:** facial comparison is not implemented. Every name-matching result is `MANUAL_REVIEW`.

### `GET /identity/{id}` — internal

Fetch an identity registration record by ID. Not exposed through the gateway.

---

## auth-service (8083)

Owns credentials, sessions, OTP, account recovery, and admin assignments.

### `POST /auth/login` — public

**Request body:**

```json
{
  "voterId": "VTR-2026-X1Y2Z3",
  "password": "the-user-password",
  "deviceId": "device-uuid-client-generated"
}
```

For admin accounts, use `username` instead of `voterId`.

**Response (200):**

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIs...",
  "refreshToken": "eyJhbGciOiJIUzI1NiIs...",
  "expiresIn": 900,
  "biometricRequired": false
}
```

If biometrics are enrolled, `biometricRequired` is `true` and the `accessToken` is a short-lived challenge. The client must call `POST /auth/login/biometric-confirm` with a signed device biometric proof to obtain the real token.

**Errors:**

- `401` — invalid credentials
- `423` — account locked after too many failed attempts
- `403` — account suspended or pending verification

### `POST /auth/login/biometric-confirm` — public

Complete login after device biometric verification.

**Request body:**

```json
{
  "challengeToken": "eyJ...",
  "biometricProof": "<base64 signed challenge with device key>"
}
```

**Response:** Same shape as `/auth/login`.

### `POST /auth/refresh` — public

Exchange a refresh token for a new access token.

**Request body:**

```json
{
  "refreshToken": "eyJ..."
}
```

**Response:** Same shape as login.

### `POST /auth/logout` — authenticated

Invalidate the current session in Redis.

**Headers:** `Authorization: Bearer <jwt>`

**Response:** `204 No Content`.

### `POST /auth/otp/verify` — public

Verify a one-time code used during registration, secondary login verification, or recovery.

**Request body:**

```json
{
  "identifier": "user@example.com",
  "code": "123456",
  "purpose": "RECOVERY"
}
```

**Response (200):**

```json
{
  "verified": true
}
```

A failed verification may return:

```json
{
  "verified": false,
  "remainingAttempts": 2
}
```

### `POST /auth/recovery/start` — public

Begin account recovery by requesting an email OTP.

**Request body:**

```json
{
  "email": "user@example.com"
}
```

**Response:** `202 Accepted`. The response should be the same whether or not the email exists, to prevent account enumeration.

### `POST /auth/recovery/confirm-otp` — public

**Request body:**

```json
{
  "email": "user@example.com",
  "code": "123456"
}
```

**Response (200):**

```json
{
  "recoveryToken": "...",
  "nextStep": "BIOMETRIC_REENROLL"
}
```

### `POST /auth/recovery/confirm-biometric` — public

Enroll a new device's biometric after OTP verification.

**Response:** Sets the recovery stage to `COOLING_OFF`. The 24-hour waiting period begins.

### `POST /auth/recovery/complete` — public

Finalize account recovery after the cooling-off period.

**Response (200):** New credentials are sent to the verified email.

### `POST /admin/assignments` — SUPER_ADMIN only

Assign an admin to a scope.

**Request body — office scope:**

```json
{
  "adminId": "uuid-of-user-with-role-ADMIN",
  "scopeType": "OFFICE",
  "scopeValue": "uuid-of-office"
}
```

**Request body — jurisdiction scope:**

```json
{
  "adminId": "uuid-of-user-with-role-ADMIN",
  "scopeType": "JURISDICTION",
  "scopeValue": "LAGOS:IKEJA"
}
```

**Response:** `201 Created`, containing the assignment.

### `GET /admin/assignments/{adminId}` — SUPER_ADMIN or the admin themselves

**Response (200):** Array of assignments.

### `DELETE /admin/assignments/{id}` — SUPER_ADMIN only

**Response:** `204 No Content`.

### `GET /admin/assignments/{adminId}/has-scope` — internal

Called by candidate-service to verify an admin's scope before candidate registration.

**Query parameters:** `scopeType=OFFICE&scopeValue=<uuid>`

**Response (200):**

```json
{
  "hasScope": true
}
```

The result may also be `{"hasScope": false}`.

---

## election-service (8084)

Owns election cycles, offices, and parties.

### `POST /elections` — SUPER_ADMIN only

Create a new election cycle.

**Request body:**

```json
{
  "year": 2027,
  "startDateTime": "2027-06-01T06:00:00Z",
  "endDateTime": "2027-06-15T18:00:00Z"
}
```

**Response (201):** The created cycle with status `SCHEDULED`.

### `GET /elections` — authenticated

List all election cycles.

**Response (200):** Array of cycles.

### `GET /elections/{id}` — authenticated

Fetch one election cycle by ID.

### `POST /elections/{id}/force-close` — SUPER_ADMIN only

End voting early. A reason is required.

**Request body:**

```json
{
  "reason": "Security incident — see incident log #42"
}
```

**Response (200):** Updated cycle with status `CLOSED`.

**Audit event:** `ELECTION_FORCE_CLOSED`, including the reason and actor ID.

### `POST /offices` — SUPER_ADMIN only

Create an office within an election cycle.

**Request body:**

```json
{
  "type": "GOVERNOR",
  "jurisdictionLevel": "STATE",
  "jurisdictionValue": "LAGOS",
  "electionCycleId": "uuid"
}
```

**Valid `type` values:** `PRESIDENT`, `GOVERNOR`, `SENATOR`, `HOUSE_OF_REPS`, `CHAIRMAN`, `COUNCILLOR`.

**Valid `jurisdictionLevel` values:**

| Office type | Jurisdiction level |
|---|---|
| President | `NATIONAL` |
| Governor | `STATE` |
| Senator | `SENATORIAL_DISTRICT` |
| House of Reps | `FEDERAL_CONSTITUENCY` |
| Chairman | `LGA` |
| Councillor | `WARD` |

**Response (201):** The created office.

### `GET /offices` — authenticated

List offices. Optional filters:

- `?electionCycleId=<uuid>` — all offices in an election cycle
- `?jurisdictionLevel=STATE&jurisdictionValue=LAGOS` — offices matching a jurisdiction

### `POST /parties` — SUPER_ADMIN only

Create a party.

**Request body:**

```json
{
  "name": "People's Democratic Party",
  "logoRef": "s3://..."
}
```

**Response:** `201 Created`.

### `GET /parties` — authenticated

List all parties.

---

## candidate-service (8085)

Owns candidate registration and approval.

### `POST /candidates` — ADMIN, scoped

Register a candidate for an office within the admin's assigned scope.

**Headers:** `Authorization: Bearer <jwt>` with role `ADMIN`.

The service calls auth-service's `/admin/assignments/{adminId}/has-scope` endpoint to verify that the admin's scope matches the office's jurisdiction.

**Request body:**

```json
{
  "name": "Bola Ahmed Tinubu",
  "partyId": "uuid",
  "officeId": "uuid",
  "jurisdictionValue": "LAGOS",
  "photoRef": "s3://...",
  "manifesto": "Free text..."
}
```

**Response (201):** Candidate with status `PENDING`.

**Errors:**

- `403` — admin's scope does not match the office's jurisdiction
- `503` — auth-service is unreachable; the check fails closed

### `GET /candidates?officeId=<uuid>` — authenticated

List candidates for an office.

By default, only candidates with status `APPROVED` are returned for ballot display. Add `?includeAll=true` for admin views.

**Response (200):** Array of candidates.

### `POST /candidates/{id}/approve` — SUPER_ADMIN only

**Response (200):** Candidate with status `APPROVED`.

**Kafka event:** `candidate.approved`; ballot-service can then include the candidate.

### `POST /candidates/{id}/reject` — SUPER_ADMIN only

**Request body:**

```json
{
  "reason": "Missing documentation"
}
```

**Response (200):** Candidate with status `REJECTED`.

---

## voter-service (8086)

Owns voter profiles, the verification queue, and turnout statistics.

### `GET /voters/me` — VOTER only

Return the caller's own profile.

**Response (200):**

```json
{
  "id": "uuid",
  "appIdentityNumber": "AIN-2026-A1B2C3D4",
  "registeredState": "LAGOS",
  "registeredLga": "Ikeja",
  "registeredWard": "Ward 5",
  "verificationStatus": "APPROVED",
  "verifiedAt": "2026-09-01T10:00:00Z"
}
```

### `GET /voters/pending-review` — ADMIN or SUPER_ADMIN

Return a paginated queue of applications awaiting verification.

**Query parameters:** `?page=0&size=20` (defaults).

**Response (200):**

```json
{
  "content": [
    {
      "id": "uuid",
      "appIdentityNumber": "...",
      "registeredState": "LAGOS",
      "verificationStatus": "PENDING_VERIFICATION",
      "submittedAt": "..."
    }
  ],
  "totalElements": 42,
  "totalPages": 3
}
```

### `POST /voters/{id}/decision` — ADMIN or SUPER_ADMIN

Approve or reject a pending application.

**Request body — approval:**

```json
{
  "decision": "APPROVED",
  "reason": null
}
```

**Request body — rejection:**

```json
{
  "decision": "REJECTED",
  "reason": "Selfie does not match identity record"
}
```

A reason is required for rejection.

**Response (200):** Updated profile.

**Kafka event:** `voter.verified`; auth-service creates the `user_account` if approved and sends credentials.

### `GET /voters/stats?state=LAGOS&lga=Ikeja` — authenticated

Return aggregate turnout statistics. Scope by state/LGA or omit the filters for national statistics.

**Response (200):**

```json
{
  "registeredVoters": 10000,
  "votedCount": 0,
  "turnoutPercent": 0.0
}
```

**Implementation note:** `votedCount` is always `0` currently. Integration with `VoterBallotStatus` is deferred.

---

## ballot-service (8087)

Owns ballot generation and vote casting. This is the most security-critical service.

### `GET /ballot/me?electionCycleId=<uuid>` — VOTER only

Return the offices and candidates the caller is eligible to vote for in the specified election cycle.

**Eligibility check:**

1. Loads the caller's `voter_profile` and registered jurisdiction.
2. Loads all office rows for the election cycle.
3. Filters offices whose `jurisdictionLevel` and `jurisdictionValue` match the voter's registration.
4. Checks `voter_ballot_status` for a `hasVoted` flag for each eligible office.
5. Fetches approved candidates. The candidate list is currently empty because `CandidateServiceClient` integration is deferred.

**Response (200):**

```json
{
  "electionCycleId": "uuid",
  "offices": [
    {
      "officeId": "uuid",
      "officeType": "GOVERNOR",
      "jurisdictionValue": "LAGOS",
      "hasVoted": false,
      "candidates": []
    }
  ]
}
```

### `POST /votes` — VOTER only

Cast a vote for one office.

**Request body:**

```json
{
  "electionCycleId": "uuid",
  "officeId": "uuid",
  "candidateId": "uuid",
  "clientIdempotencyKey": "optional-uuid"
}
```

**Server-side checks, in order:**

1. Election is `ACTIVE`.
2. Voter is eligible for the office based on jurisdiction.
3. Voter has not already voted for this office. This is checked through `voter_ballot_status`; a database unique constraint enforces the one-vote guarantee.
4. Candidate exists and is `APPROVED` for the office.

**Response (200):**

```json
{
  "ballotToken": "uuid",
  "acceptedAt": "2026-10-25T14:32:00Z"
}
```

**Kafka event:** `vote.cast`; tally-service consumes the event and counts the vote.

**Errors:**

- `409` — already voted for this office
- `403` — not eligible for this office
- `410` — election closed

**Implementation note:** `clientIdempotencyKey` is accepted but not yet used for deduplication. The database unique constraint is the actual one-vote guarantee. Retries after network failures should therefore be handled carefully until idempotency support is implemented.

---

## tally-service (8088)

Owns vote decryption, aggregation, and the hash-chained tally.

### `GET /tally/{officeId}?electionCycleId=<uuid>` — authenticated

Return the current aggregate tally for an office.

**Response (200):**

```json
{
  "officeId": "uuid",
  "electionCycleId": "uuid",
  "candidates": [
    {
      "candidateId": "uuid",
      "count": 1234
    },
    {
      "candidateId": "uuid",
      "count": 5678
    }
  ],
  "totalVotes": 6912,
  "lastUpdated": "2026-10-25T14:32:00Z"
}
```

The response contains aggregate counts only, never individual votes.

### `GET /tally/{officeId}/export?electionCycleId=<uuid>` — authenticated

Export the full hash-chained history for independent verification.

**Response (200):** JSON array of `tally_entry` rows, each containing:

- `sequenceNumber`
- `candidateId`
- `aggregateCount`
- `previousHash`
- `currentHash`
- `updatedAt`

**Verification procedure:**

```text
For each entry N:
  expected_hash = SHA256(
    electionCycleId || "|" ||
    officeId || "|" ||
    candidateId || "|" ||
    aggregateCount || "|" ||
    previousHash
  )
  assert expected_hash == currentHash
  if N > 0:
    assert previousHash == entry[N-1].currentHash
```

Any mismatch indicates a chain break and may be evidence of tampering. The verifier must also account for the implementation's exact serialization, encoding, and hash format.

---

## live-results-service (8089)

Broadcasts aggregate results over WebSocket.

### `WS /ws` — public

STOMP over SockJS. Connect, then subscribe to:

```text
/topic/live-results/{electionCycleId}/{officeId}
```

**Message format:**

```json
{
  "electionCycleId": "uuid",
  "officeId": "uuid",
  "candidateId": "uuid",
  "newCount": 1235,
  "currentHash": "...",
  "updatedAt": "2026-10-25T14:32:00Z"
}
```

**Results visibility:**

- While an election is open, only an aggregate turnout broadcast is sent, with no per-candidate counts, unless `results-visible-before-close=true`.
- After the election closes, per-candidate counts are broadcast.

### `GET /live-results/{electionCycleId}/{officeId}/snapshot` — public

REST fallback for clients that do not use WebSocket.

**Response (200):** Same shape as the latest WebSocket message.

---

## notification-service (8090)

Has no public business REST endpoints. It is event-driven.

**Consumes:**

- `notification.requested` — from any service
- `recovery.requested` — from auth-service

**Delivery channels:**

- **Email:** Brevo SMTP, configured with `BREVO_SMTP_*` variables in `.env`
- **SMS:** Stub implementation (`NoOpSmsProvider`); delivery always fails and a warning is logged

**Health check:** `GET /actuator/health`.

---

## audit-service (8091)

Maintains an append-only audit log.

### `GET /audit` — SUPER_ADMIN only

Return a paginated query of audit entries.

**Query parameters:**

- `actionType=ADMIN_ASSIGNED` — optional filter by action type
- `actorId=<uuid>` — optional filter by actor
- `page=0` — default page
- `size=20` — default page size, maximum 100

**Response (200):**

```json
{
  "content": [
    {
      "eventId": "uuid",
      "actorId": "uuid",
      "actorRole": "SUPER_ADMIN",
      "actionType": "ADMIN_ASSIGNED",
      "targetId": "uuid",
      "reason": null,
      "metadata": {
        "scopeType": "OFFICE"
      },
      "occurredAt": "2026-10-25T14:32:00Z"
    }
  ],
  "totalElements": 42,
  "totalPages": 3
}
```

**Valid `actionType` values:**

- `ADMIN_ASSIGNED`
- `CANDIDATE_APPROVED`
- `ELECTION_FORCE_CLOSED`
- `VOTER_VERIFIED`
- `VOTER_REJECTED`
- `RECOVERY_REQUESTED`
- `LOGIN_DEVICE_CHANGED`
- `IDENTITY_DUPLICATE_FLAGGED`

---

## api-gateway (8080)

Routes requests to downstream services. It has no domain endpoints of its own.

### Permitted actuator endpoints

- `GET /actuator/health`
- `GET /actuator/info`
- `GET /actuator/gateway/routes` — lists configured routes

Treat detailed route information as operational metadata; expose it only where appropriate for the deployment environment.

### Rate limits

According to `RateLimitFilter`:

| Request category | Limit |
|---|---:|
| Anonymous, per IP | 60 requests/minute |
| Authenticated, per user | 120 requests/minute |
| Login endpoints, per IP | 10 requests/minute |

**Rate-limited response:** `429 Too Many Requests` with a `Retry-After` header.

---

## HTTP status code reference

| Code | Meaning | When |
|---:|---|---|
| `200` | OK | Successful GET/PUT or successful operation returning a body |
| `201` | Created | Successful POST that creates a resource |
| `202` | Accepted | Asynchronous operation started, such as recovery |
| `204` | No Content | Successful operation with no response body, such as DELETE |
| `400` | Bad Request | Validation failure or malformed input |
| `401` | Unauthorized | Missing/invalid JWT or expired token |
| `403` | Forbidden | Valid authentication but insufficient role or scope |
| `404` | Not Found | Resource does not exist or endpoint is blocked by the gateway |
| `409` | Conflict | Duplicate resource or already-voted conflict |
| `410` | Gone | Election closed; vote cannot be cast |
| `423` | Locked | Account locked after failed login attempts |
| `429` | Too Many Requests | Rate limit exceeded |
| `500` | Internal Server Error | Unhandled exception; consult logs using the correlation ID |
| `503` | Service Unavailable | Downstream dependency unreachable |

### Error response shape

All services are intended to return a consistent error structure:

```json
{
  "type": "about:blank",
  "title": "Unauthorized",
  "status": 401,
  "detail": "Authentication required",
  "instance": "/auth/login",
  "timestamp": "2026-10-25T14:32:00Z",
  "correlationId": "uuid",
  "errors": {}
}
```

`correlationId` should match the `X-Correlation-Id` header if the client supplied one; otherwise, the gateway generates it. Search logs by this ID to trace a request. Confirm the exact behavior against the deployed exception handlers and gateway filters.

---

## Common request patterns

### Get a JWT and call an admin endpoint

```bash
# 1. Log in
TOKEN=$(curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"superadmin","password":"<seeded-password>"}' \
  | jq -r .accessToken)

# 2. Use the token
curl http://localhost:8080/audit \
  -H "Authorization: Bearer $TOKEN"
```

Replace `<seeded-password>` with the locally configured development credential. Do not commit real credentials or paste tokens into public logs or issue trackers.

### Cast a vote (bypassing the gateway in development)

```bash
curl -X POST http://localhost:8087/votes \
  -H "Content-Type: application/json" \
  -H "X-User-Id: <voter-uuid>" \
  -H "X-User-Role: VOTER" \
  -d '{
    "electionCycleId": "...",
    "officeId": "...",
    "candidateId": "..."
  }'
```

**Development security warning:** this request demonstrates direct-service access only. The identity headers are not proof of authentication. Do not use this pattern in production or for any real election. Keep service ports private and enforce authentication and authorization at a trusted boundary.

### Check the tally through the gateway

```bash
curl "http://localhost:8080/tally/<office-id>?electionCycleId=<cycle-id>" \
  -H "Authorization: Bearer <jwt>"
```

Use a valid JWT with an appropriate role. Do not assume that manually supplied `X-User-Id` or `X-User-Role` headers are trusted or honored by the gateway.

---

## What this reference does NOT cover

- **Request validation rules:** Specific regex and length constraints are defined by the `@Valid` annotations on each DTO and are exposed in Swagger UI.
- **Full request/response schemas:** Swagger UI provides the complete documented schemas.
- **WebSocket protocol details:** STOMP frame format is defined by the STOMP specification.
- **Rate-limit header semantics:** See the gateway's `RateLimitFilter` source.
- **Error codes per endpoint:** Swagger UI lists the documented error responses for each endpoint.

For interactive exploration, use Swagger UI at:

`http://localhost:8080/webjars/swagger-ui/index.html`

This document is intended for grep-style lookup when you know what you need but not which service hosts it.

**Project scope reminder:** this is a personal, non-official election-system simulation for learning and portfolio demonstration. It is not an INEC system and should not be used to conduct official Nigerian elections or other high-stakes elections without substantial independent security, privacy, legal, operational, and electoral-integrity review.
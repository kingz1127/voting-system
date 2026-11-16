# API Reference

**Consolidated 7-Service Architecture**

---

## Base URLs

- **Through API Gateway (Intended):** `http://localhost:8080`
- **Interactive Swagger Documentation:** `http://localhost:8080/swagger-ui.html`

### Route Mapping

| Path Prefix | Target Service | Internal Port |
|---|---|---|
| `/identity/**`, `/auth/**`, `/admin/**` | `auth-service` | 8083 |
| `/elections/**`, `/offices/**`, `/parties/**`, `/candidates/**`, `/uploads/**` | `election-service` | 8084 |
| `/voters/**` | `voter-service` | 8086 |
| `/ballot/**`, `/votes/**` | `ballot-service` | 8087 |
| `/tally/**`, `/live-results/**`, `/ws/**` | `tally-service` | 8088 |
| `/audit/**` | `notification-service` | 8090 |

---

## 1. `auth-service` (Port 8083)

### Identity Registration & Email Verification
- `POST /identity/register` — Register for an App Identity Number (AIN). Returns `PENDING_EMAIL_VERIFICATION`.
- `POST /identity/verify-email` — Submit 6-digit OTP received via email to activate AIN (`EMAIL_VERIFIED`).
- `POST /identity/{id}/resend-verification` — Request a new email verification code (anti-enumeration 202).
- `POST /identity/verify` — *(Internal only, blocked at Gateway)* Cross-checks citizen details during voter registration. Requires `X-Service-Token`.

### Authentication & Lifecycle
- `POST /auth/login` — Authenticate using Login ID / Voter ID and password. Returns access and refresh tokens.
- `POST /auth/refresh` — Rotate access token and refresh token.
- `POST /auth/logout` — Invalidate session.
- `POST /auth/change-password` — Change password (required on first login for invited admins).
- `POST /auth/otp/verify` — Verify one-time passcode.
- `POST /auth/otp/resend` — Request new OTP.
- `POST /auth/recovery/start` — Initiate multi-stage account recovery.
- `POST /auth/recovery/confirm-otp` — Verify recovery OTP.
- `POST /auth/recovery/confirm-biometric` — Confirm hardware biometric re-enrollment & start cooling-off period.
- `POST /auth/recovery/complete` — Finalize password reset after cooling-off period elapses.

### Admin Assignment (Super Admin Only)
- `POST /admin/assignments` — Grant scope (`OFFICE` or `JURISDICTION`) to an Admin.
- `GET /admin/assignments/{adminId}` — View active scope grants.
- `DELETE /admin/assignments/{assignmentId}` — Revoke scope grant.
- `GET /internal/has-scope` — *(Internal only)* Verifies if an admin is scoped to an office.

---

## 2. `election-service` (Port 8084)

### Election Cycles, Offices & Parties
- `POST /elections` — Create election cycle (`SUPER_ADMIN`).
- `GET /elections` — List election cycles.
- `GET /elections/{id}` — Fetch specific election cycle.
- `POST /elections/{id}/force-close` — Emergency early closure with mandatory reason (`SUPER_ADMIN`).
- `POST /offices` — Define elective office within a cycle (`SUPER_ADMIN`).
- `GET /offices` — Filter offices by election cycle or jurisdiction.
- `POST /parties` — Register political party (`SUPER_ADMIN`).
- `GET /parties` — List registered political parties.

### Candidate Management & Uploads
- `POST /candidates` — Nominate candidate for an office (`ADMIN` scoped to that office).
- `GET /candidates?officeId={id}` — List candidates for an office (optional filter: `status=APPROVED`).
- `POST /candidates/{id}/approve` — Approve pending candidate (`SUPER_ADMIN`).
- `POST /candidates/{id}/reject` — Reject pending candidate with reason (`SUPER_ADMIN`).
- `POST /uploads/candidate-photo` — Upload candidate portrait image (`ADMIN` / `SUPER_ADMIN`).
- `GET /uploads/candidate-photos/{filename}` — Public access to candidate portrait images.

---

## 3. `voter-service` (Port 8086)

### Citizen Accreditation & Admin Review
- `POST /voters/register` — Citizen submits AIN, name, and LGA to enter the Admin Review Queue.
- `GET /voters/me` — Authenticated voter checks their own registration status (`VOTER`).
- `GET /voters/pending-review` — Paginated FIFO queue of applicants awaiting review (`ADMIN` / `SUPER_ADMIN`).
- `GET /voters/{id}` — Inspect individual applicant profile and fraud risk indicators.
- `POST /voters/{id}/decision` — Approve or reject applicant (`ADMIN` / `SUPER_ADMIN`). Approval issues permanent `VTR-YYYY-XXXXXXXX` Voter ID.
- `GET /voters/stats?state={STATE}&lga={LGA}` — Live voter registration and turnout aggregates.

---

## 4. `ballot-service` (Port 8087)

### Voting Engine
- `GET /ballot/me?electionCycleId={id}` — Returns accredited offices the caller is eligible to vote for, including `hasVoted` status (`VOTER`).
- `POST /votes` — Cast an encrypted ballot for an office (`VOTER`).
    - **Body:** `{ "electionCycleId": "...", "officeId": "...", "candidateId": "..." }`
    - **Response:** `201 Created` with opaque `ballotToken` receipt.
    - **Guarantees:** Atomic 1-vote constraint; payload choice is encrypted at rest using AES-256-GCM.

---

## 5. `tally-service` (Port 8088)

### Ledger & Realtime Results
- `GET /tally/{officeId}?electionCycleId={id}` — Aggregate vote counts per candidate.
- `GET /tally/{officeId}/export?electionCycleId={id}` — Export complete SHA-256 hash-chained cryptographic ledger for public verification.
- `GET /live-results/{electionCycleId}/{officeId}/snapshot` — REST fallback for live results snapshots.
- `WS /ws` — STOMP over SockJS endpoint. Subscribe to `/topic/live-results/{electionCycleId}/{officeId}` for real-time push updates.

---

## 6. `notification-service` (Port 8090)

### System Audit Log Ledger
- `GET /audit` — Paginated audit log queryable by `SUPER_ADMIN`.
    - **Query Parameters:** `actionType`, `actorId`, `page`, `size`.
    - **Event Coverage:** Admin scope changes, candidate approvals, force-closures, voter verifications, duplicate identity detections.

---

## 7. `api-gateway` (Port 8080)

- `GET /actuator/health` — Probes health of the gateway edge.
- `GET /swagger-ui.html` — Aggregated OpenAPI UI displaying documentation across all 6 downstream microservices.
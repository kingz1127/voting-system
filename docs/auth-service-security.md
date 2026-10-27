# Auth-service security model

This document describes the security mechanisms in the auth service:
how passwords are handled, how tokens work, how the single-session rule
is enforced, and how the newer rate limits and service-token pattern
fit into the picture.

## Passwords

- **Hashing algorithm:** BCrypt, cost factor 12. Chosen because it's
  adaptive (cost can be increased as hardware improves), self-describing
  (old hashes still verify with their original cost), and battle-tested.
  Argon2id would be preferable on new deployments; a future ADR will
  document a migration path (rehash-on-login is the standard).
- **Storage:** only the hash is stored. Plaintext passwords are never
  logged, never persisted, never returned in any response.
- **Comparison:** `passwordEncoder.matches(...)` uses constant-time
  comparison internally (Spring Security handles this).
- **Account lockout:** 5 failed attempts → account locked for 15 minutes.
  The `Retry-After` header on a 423 response tells the client how long to
  wait.

### Known timing concern

`AuthServiceImpl.login` calls `users.findByLoginId(...).orElseThrow(...)`.
For a nonexistent user, this is fast (no BCrypt verification). For an
existing user, this is slow (~250ms for BCrypt). The timing difference
reveals whether a loginId exists.

**Mitigation status:** partial. The rate limiter (`LOGIN` bucket) limits
the burst rate of account probing, but does not eliminate the timing
signal. A full fix (running a dummy BCrypt verification on misses) is
tracked as AUTH-TIMING-01 and will be added in a follow-up PR.

## Tokens

- **Access token:** JWT, HS256, 15-minute lifetime, 32-byte secret.
  Contains `sub` (userId), `jti`, `sid` (sessionId), `role`, `iss`,
  `iat`, `exp`. **No PII** beyond identifiers.
- **Refresh token:** 32 random bytes, base64url-encoded. **Not a JWT.**
  Stored server-side in Redis as a SHA-256 hash. Rotated on every
  refresh call. The old refresh token becomes invalid immediately.
- **Signing key:** required outside the `dev` profile. In `dev`, an
  ephemeral key is generated with a loud warning; all tokens become
  invalid on restart. Generate with `openssl rand -base64 32` and set
  `JWT_SIGNING_KEY`.

## Sessions

- **Single active session per user.** Logging in on a new device requires
  `forceLogout=true` on the login request, which deletes the existing
  session before creating a new one. If `forceLogout=false` and a
  session exists, login returns 409 with the existing sessionId.
- **Session storage:** Redis. Session records include `userId`,
  `deviceId`, `refreshTokenHash`, `createdAt`, `lastSeenAt`. Sessions
  survive auth-service restarts (Redis persistence) but not Redis
  restarts. A Redis restart forces re-login, which is acceptable for a
  voting system.
- **Session invalidation:** `logout` deletes the session; the next
  request with the same access token fails the session check in
  `JwtAuthenticationFilter` and is treated as anonymous. Access tokens
  are not blacklisted separately; the session is the source of truth.

## Rate limits

Rate limiting is a defence in depth, not a primary defence. The
gateway provides per-IP rate limiting (documented in `README.md`).
Auth-service provides per-account rate limiting to catch cases the
gateway misses:

| Bucket | Subject | Capacity | Refill |
|---|---|---|---|
| `LOGIN` | `loginId` | 5 | 5 min |
| `OTP_RESEND` | `userId:purpose` | 3 | 15 min |
| `RECOVERY_START_IP` | `ipHash` | 5 | 1 hour |
| `RECOVERY_START_USER` | `userId` | 3 | 1 hour |
| `RECOVERY_OTP` | `recoveryId` | 5 | 15 min |

**Rate-limit-first ordering.** All rate-limited endpoints check the
bucket *before* looking up the user or session. This is deliberate: if
we looked up the user first, an attacker could distinguish valid from
invalid accounts by the timing of the rate-limit rejection (invalid
accounts would trigger the rate limiter faster because there's no BCrypt
verification to slow them down). Rate-limit-first makes the timing
response the same for both paths.

**Rate limit does not replace lockout.** The lockout mechanism (5
failed passwords → 15 minute lock) is per-account and persists across
restarts. The rate limiter is per-bucket and in-memory (a restart resets
it). They cover different attack shapes:
- Lockout catches sustained attempts on one account.
- Rate limit catches bursts across many accounts.

**In-memory vs distributed.** `RateLimitServiceImpl` uses a
`ConcurrentHashMap<String, Bucket>`. In a multi-instance deployment,
each instance has its own buckets, so an attacker gets N times the rate
limit by hitting N instances. A distributed implementation (Bucket4j
with Redis backend) is a future PR. The gateway's per-IP limit is
distributed (Redis-backed) so it remains the primary defence.

## Internal service-to-service auth

Internal endpoints under `/internal/**` are authenticated with the
`X-Service-Token` header. The token is a shared secret configured via
`AUTH_INTERNAL_SERVICE_TOKEN`. It must be at least 32 bytes of
high-entropy data.

**Constant-time comparison.** `InternalServiceTokenValidator` compares
SHA-256 digests of the presented and configured token using
`MessageDigest.isEqual`. This avoids timing side-channels that would
let an attacker brute-force the token byte-by-byte.

**Fail-closed.** If `AUTH_INTERNAL_SERVICE_TOKEN` is unset or empty,
any request to `/internal/**` is rejected with 401. This is the correct
behaviour: an unconfigured deployment cannot accidentally expose the
endpoints.

**Gateway exclusion.** The gateway must not route `/internal/**`
publicly. The current `SecurityConfig` for the gateway (see
`api-gateway/src/main/resources/application.yml`) has no `/internal`
route, so calls to `/internal/**` on the gateway return 404. This is
correct — internal endpoints are reached directly, service-to-service.

**Scope of the shared token.** Currently every service uses the same
`AUTH_INTERNAL_SERVICE_TOKEN`. This means a compromised
notification-service could call `/internal/has-scope` on auth-service.
Per-service tokens or mTLS are the correct fix. Documented as ADR-017
(planned).

## OTP flow

- **OTP is 6 digits**, cryptographically random.
- **Stored hash:** SHA-256 of the OTP value. The plaintext never
  persists.
- **TTL:** 5 minutes.
- **Max attempts:** 5 per issued OTP. On the 6th wrong attempt, the OTP
  is deleted and `OtpAttemptsExceededException` (429) is thrown.
- **Single-use:** on successful verification, the OTP is deleted
  immediately.
- **Resend:** invalidates any existing OTP for the same (user, purpose)
  and issues a new one. Rate-limited per `RateLimitBuckets.OTP_RESEND`.
- **Anti-enumeration on resend:** the resend response is always 202 with
  the same message, regardless of whether the userId exists, is active,
  or has a valid purpose.

## Recovery flow

Multi-stage, cooling-off based:

1. `POST /auth/recovery/start` — issues OTP. **PR 3b will make this
   anti-enumeration** (current behaviour returns 400 for unknown emails).
2. `POST /auth/recovery/confirm-otp` — verifies the OTP.
3. `POST /auth/recovery/confirm-biometric` — records new device ID.
4. **Cooling-off period** (default 24 hours) begins.
5. `POST /auth/recovery/complete` — only succeeds after cooling-off.
   **PR 3b will add a `newPassword` field and reset the password.**

The cooling-off window is the point: the user's registered email is
notified at step 1, and they have 24 hours to cancel a fraudulent
recovery by logging in normally.

**Known limitation (PR 3b fix):** the current `completeRecovery` does
not reset the password. This means an attacker with a stolen password
can recover the account (via the victim's email), then log back in
with the stolen password. PR 3b closes this by requiring a new password
on completion.

## Dev-only conveniences

- **`app.otp.dev-log-otp=true`** — logs the plaintext OTP. Enabled only
  in the `dev` profile via `application-dev.yml`. Never enable in any
  other profile.
- **`app.jwt.secret` fallback** — in dev, if unset, an ephemeral key is
  generated. Logs a loud warning. In any other profile, startup fails.
- **`DevDataSeeder`** — seeds a SUPER_ADMIN account in dev. **PR 3b
  replaces this** with an env-var-driven seeder that also works outside
  dev (using `SUPER_ADMIN_BOOTSTRAP_PASSWORD`).

## Open issues and future work

- **AUTH-TIMING-01:** BCrypt timing signal on nonexistent accounts.
- **AUTH-ROTATION-01:** BCrypt cost factor is not re-evaluated as
  hardware improves. Rehash-on-login is the standard fix.
- **ADR-017:** per-service internal tokens or mTLS to replace the
  shared `AUTH_INTERNAL_SERVICE_TOKEN`.
- **Distributed rate limiting:** Bucket4j with Redis backend for
  multi-instance deployments.
- **Recovery flow hardening** (PR 3b): anti-enumeration, notify on
  start, password reset on completion.
/**
 * Backend contract: Batch 11.3 (docs/api-reference.md).
 *
 * The backend accepts ONE OF `voterId` or `username`, plus a required
 * `deviceId`. The client should send exactly one of `voterId` /
 * `username`, never both.
 */
export type LoginRequest =
  | { voterId: string; password: string; deviceId: string }
  | { username: string; password: string; deviceId: string };

/**
 * Response shape is IDENTICAL across:
 *   - POST /auth/login
 *   - POST /auth/login/biometric-confirm
 *   - POST /auth/refresh
 *
 * When `biometricRequired: true`, the `accessToken` field is a
 * short-lived CHALLENGE token, not a usable access token. The client
 * must call /auth/login/biometric-confirm with it before any other
 * authenticated request will succeed.
 *
 * There is no user object in this response — the client derives role
 * and sub by decoding the JWT (see api/jwt.ts). Backend gap: if the
 * JWT omits `role`/`sub`, we need a /auth/me endpoint.
 */
export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  /** Access token TTL in SECONDS (field name is `expiresIn`, not `expiresInSeconds`) */
  expiresIn: number;
  /** True only when biometrics are enrolled for this account */
  biometricRequired: boolean;
}

/**
 * Request to /auth/login/biometric-confirm.
 *
 * ASSUMPTION (verify against running backend):
 *   `challengeToken === accessToken` returned from the login call when
 *   `biometricRequired: true`. If the backend returns a distinct
 *   `challengeToken` field that we're not seeing in the docs, this is
 *   the file to change — nothing else needs to move.
 *
 * `biometricProof` is a base64 signature of the challenge, produced by
 * a device-held key. The exact signing scheme is a Phase 2 deliverable
 * and is a documented blocker until the backend team confirms the
 * verification method.
 */
export interface BiometricConfirmRequest {
  challengeToken: string;
  biometricProof: string;
}

/**
 * /auth/refresh takes ONLY the refresh token. No deviceId.
 */
export interface RefreshRequest {
  refreshToken: string;
}

/**
 * Client-side view of the logged-in user, derived from the JWT.
 * NOTE: `role` and `sub` must exist as JWT claims. If they don't,
 * this whole object is empty and we need a backend /auth/me endpoint.
 */
export interface AuthenticatedUser {
  /** JWT `sub` claim — the user UUID */
  id: string;
  role: 'SUPER_ADMIN' | 'ADMIN' | 'VOTER';
  /** Seconds since epoch; from JWT `exp` claim */
  tokenExpiresAt: number;
}
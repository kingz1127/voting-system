import type { AuthenticatedUser } from '@nv/shared';

/**
 * Decode a JWT payload WITHOUT signature verification.
 *
 * This is safe ONLY because we're decoding a token the backend just
 * handed us over HTTPS — we are not trusting it for authorization, only
 * for reading claims to render UI. Every protected endpoint re-verifies
 * the token server-side.
 *
 * BACKEND GAP (flagged in docs/frontend-guide.md): the login response
 * does not include a user object, so we depend on the JWT containing
 * `sub` (UUID) and `role`. If your backend omits either, login will
 * fail with a clear error and a /auth/me endpoint must be added.
 */
export function decodeJwt(token: string): AuthenticatedUser {
  const parts = token.split('.');
  if (parts.length !== 3) {
    throw new Error('Malformed JWT — expected 3 dot-separated segments.');
  }

  let payload: Record<string, unknown>;
  try {
    const normalized = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = normalized + '='.repeat((4 - (normalized.length % 4)) % 4);
    payload = JSON.parse(atob(padded));
  } catch {
    throw new Error('Unable to decode JWT payload.');
  }

  const sub = payload['sub'];
  const role = payload['role'];
  const exp = payload['exp'];

  if (typeof sub !== 'string' || sub.length === 0) {
    throw new Error(
      'JWT is missing a `sub` claim. The frontend needs this to identify ' +
        'the user — ask the backend team to include it, or add a /auth/me endpoint.',
    );
  }
  if (role !== 'SUPER_ADMIN' && role !== 'ADMIN' && role !== 'VOTER') {
    throw new Error(
      'JWT `role` claim is missing or has an unexpected value: ' + String(role),
    );
  }
  if (typeof exp !== 'number') {
    throw new Error('JWT is missing a numeric `exp` claim.');
  }

  return { id: sub, role, tokenExpiresAt: exp };
}
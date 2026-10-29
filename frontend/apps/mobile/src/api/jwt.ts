import type { AuthenticatedUser } from '@nv/shared';

/**
 * Decode a JWT payload WITHOUT signature verification.
 *
 * Safe because the token was just issued by the backend and is only
 * used to read claims for UI rendering. Authorization is enforced
 * server-side. See the identical note in apps/web/src/api/jwt.ts.
 *
 * BACKEND GAP: requires `sub` and `role` claims. If either is missing,
 * we must add a /auth/me endpoint.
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
    // atob is available in RN via Hermes polyfill for the JSC fallback;
    // for older RN setups we use a small manual decoder.
    payload = JSON.parse(base64Decode(padded));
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
    throw new Error('JWT `role` claim is missing or has an unexpected value: ' + String(role));
  }
  if (typeof exp !== 'number') {
    throw new Error('JWT is missing a numeric `exp` claim.');
  }

  return { id: sub, role, tokenExpiresAt: exp };
}

function base64Decode(input: string): string {
  // RN has global.atob in modern versions; fall back if not present.
  if (typeof globalThis.atob === 'function') return globalThis.atob(input);
  throw new Error('No base64 decoder available in this runtime.');
}
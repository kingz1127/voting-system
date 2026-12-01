// import type { AuthenticatedUser } from '@nv/shared';
//
// /**
//  * Minimal base64 decode. Avoids `globalThis.atob` because the mobile
//  * TS `lib` set doesn't include it (RN 0.75 provides it at runtime, but
//  * TS doesn't know). Base64url is converted to standard base64 first.
//  */
// const B64 = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';
//
// function b64Decode(input: string): string {
//   // Convert base64url → base64
//   let s = input.replace(/-/g, '+').replace(/_/g, '/');
//   while (s.length % 4 !== 0) s += '=';
//   s = s.replace(/=+$/, '');
//
//   let bits = 0;
//   let value = 0;
//   const output: number[] = [];
//
//   for (let i = 0; i < s.length; i++) {
//     const c = s[i];
//     const idx = B64.indexOf(c);
//     if (idx === -1) throw new Error('Invalid base64');
//     value = (value << 6) | idx;
//     bits += 6;
//     if (bits >= 8) {
//       bits -= 8;
//       output.push((value >> bits) & 0xff);
//     }
//   }
//
//   // Decode UTF-8
//   let result = '';
//   for (let i = 0; i < output.length; i++) {
//     result += String.fromCharCode(output[i]);
//   }
//   try {
//     return decodeURIComponent(
//       result
//         .split('')
//         .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
//         .join(''),
//     );
//   } catch {
//     return result;
//   }
// }
//
// export function decodeJwt(token: string): AuthenticatedUser {
//   const parts = token.split('.');
//   if (parts.length !== 3) {
//     throw new Error('Malformed JWT — expected 3 dot-separated segments.');
//   }
//
//   let payload: Record<string, unknown>;
//   try {
//     payload = JSON.parse(b64Decode(parts[1]));
//   } catch {
//     throw new Error('Unable to decode JWT payload.');
//   }
//
//   const sub = payload['sub'];
//   const role = payload['role'];
//   const exp = payload['exp'];
//
//   if (typeof sub !== 'string' || sub.length === 0) {
//     throw new Error(
//       'JWT is missing a `sub` claim. The frontend needs this to identify ' +
//         'the user — ask the backend team to include it, or add a /auth/me endpoint.',
//     );
//   }
//   if (role !== 'SUPER_ADMIN' && role !== 'ADMIN' && role !== 'VOTER') {
//     throw new Error(
//       'JWT `role` claim is missing or has an unexpected value: ' + String(role),
//     );
//   }
//   if (typeof exp !== 'number') {
//     throw new Error('JWT is missing a numeric `exp` claim.');
//   }
//
//   return { id: sub, role, tokenExpiresAt: exp };
// }


import { Buffer } from 'buffer';
import type { AuthenticatedUser } from '@nv/shared';

export function decodeJwt(token: string): AuthenticatedUser {
  if (!token || typeof token !== 'string') {
    throw new Error('Token must be a non-empty string.');
  }

  const parts = token.split('.');
  if (parts.length !== 3) {
    throw new Error('Invalid JWT format.');
  }

  try {
    const base64Url = parts[1];
    const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
    const jsonPayload = Buffer.from(base64, 'base64').toString('utf8');
    const payload = JSON.parse(jsonPayload);

    if (!payload.sub) {
      throw new Error('JWT token missing subject (sub).');
    }

    return {
      id: payload.sub,
      role: (payload.role || payload.roles?.[0] || 'VOTER') as 'SUPER_ADMIN' | 'ADMIN' | 'VOTER',
      sessionId: payload.sessionId || '',
      tokenExpiresAt: typeof payload.exp === 'number' ? payload.exp : 0,
      email: payload.email,
    };
  } catch (err: any) {
    throw new Error(`Failed to decode authentication token: ${err.message}`);
  }
}
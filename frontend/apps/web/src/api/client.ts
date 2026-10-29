import axios, {
  AxiosError,
  type AxiosInstance,
  type InternalAxiosRequestConfig,
} from 'axios';
import type { ApiErrorResponse, AuthResponse } from '@nv/shared';
import { config } from '../constants/config';

/**
 * Single axios instance. All requests go through this.
 *
 * Token storage: in-memory only per Master Frontend Prompt §3.6 — never
 * localStorage for tokens. On page refresh the user must log in again.
 * A production deployment would move to httpOnly refresh cookies; that
 * requires a backend change and is documented as a limitation.
 */

interface Tokens {
  accessToken: string | null;
  refreshToken: string | null;
}
const tokens: Tokens = { accessToken: null, refreshToken: null };

export function setTokens(next: Partial<Tokens>) {
  if (next.accessToken !== undefined) tokens.accessToken = next.accessToken;
  if (next.refreshToken !== undefined) tokens.refreshToken = next.refreshToken;
}
export function clearTokens() {
  tokens.accessToken = null;
  tokens.refreshToken = null;
}
export function getAccessToken(): string | null {
  return tokens.accessToken;
}

let onLogout: (() => void) | null = null;
export function registerLogoutHandler(fn: () => void) {
  onLogout = fn;
}

export const api: AxiosInstance = axios.create({
  baseURL: config.apiBaseUrl,
  timeout: 30_000,
  headers: { 'Content-Type': 'application/json' },
});

api.interceptors.request.use((cfg: InternalAxiosRequestConfig) => {
  if (tokens.accessToken) {
    cfg.headers.Authorization = `Bearer ${tokens.accessToken}`;
  }
  return cfg;
});

// --- Concurrent-refresh protection ---------------------------------------

let refreshPromise: Promise<string> | null = null;

async function refreshAccessToken(): Promise<string> {
  if (!tokens.refreshToken) throw new Error('No refresh token');
  const { data } = await axios.post<AuthResponse>(
    `${config.apiBaseUrl}/auth/refresh`,
    { refreshToken: tokens.refreshToken },
    { timeout: 15_000 },
  );
  setTokens({ accessToken: data.accessToken, refreshToken: data.refreshToken });
  return data.accessToken;
}

api.interceptors.response.use(
  (res) => res,
  async (error: AxiosError<ApiErrorResponse>) => {
    const original = error.config as
      | (InternalAxiosRequestConfig & { _retried?: boolean })
      | undefined;

    if (
      error.response?.status === 401 &&
      original &&
      !original._retried &&
      tokens.refreshToken &&
      !original.url?.includes('/auth/login') &&
      !original.url?.includes('/auth/refresh')
    ) {
      original._retried = true;
      try {
        refreshPromise ??= refreshAccessToken().finally(() => {
          refreshPromise = null;
        });
        const newToken = await refreshPromise;
        original.headers.Authorization = `Bearer ${newToken}`;
        return api(original);
      } catch {
        clearTokens();
        onLogout?.();
      }
    }
    return Promise.reject(error);
  },
);

// --- Error normalization -------------------------------------------------

export interface NormalizedApiError {
  status: number;
  /** User-facing message, derived from `detail` per RFC 9457 */
  message: string;
  /** Backend `title` — useful for logging and for distinguishing 403 causes */
  title?: string;
  fieldErrors?: Record<string, string>;
  correlationId?: string;
  /** Parsed Retry-After seconds for 429 */
  retryAfterSeconds?: number;
}

export function normalizeApiError(error: unknown): NormalizedApiError {
  if (axios.isAxiosError<ApiErrorResponse>(error)) {
    const res = error.response;
    if (res) {
      const body = res.data;
      const retryAfter = parseRetryAfter(res.headers?.['retry-after']);
      const fallback = defaultMessageFor(res.status, retryAfter);
      return {
        status: res.status,
        message: body?.detail ?? fallback,
        title: body?.title,
        fieldErrors: body?.errors,
        correlationId: body?.correlationId,
        retryAfterSeconds: retryAfter,
      };
    }
    return { status: 0, message: "You're offline or the server is unreachable." };
  }
  return { status: 0, message: 'Something went wrong. Please try again.' };
}

function parseRetryAfter(header: unknown): number | undefined {
  if (typeof header !== 'string') return undefined;
  const asNumber = Number(header);
  if (Number.isFinite(asNumber) && asNumber >= 0) return asNumber;
  // Retry-After can also be an HTTP-date; ignore that form for now.
  return undefined;
}

function defaultMessageFor(status: number, retryAfter?: number): string {
  switch (status) {
    case 400: return 'Please check the form and try again.';
    case 401: return 'Invalid credentials, or your session has expired.';
    case 403: return "You don't have permission to sign in. If you believe this is wrong, contact support.";
    case 404: return 'Not found.';
    case 409: return 'That conflicts with an existing record.';
    case 410: return 'The election is closed.';
    case 423: return 'Your account is locked after too many failed attempts. Contact support to unlock it.';
    case 429: return retryAfter !== undefined
      ? `Too many requests. Try again in ${retryAfter} seconds.`
      : 'Too many requests. Please wait a moment and try again.';
    case 500: return 'Something went wrong on our side. Please try again.';
    case 503: return 'A required service is unavailable. Please try again in a moment.';
    default:  return 'Something went wrong. Please try again.';
  }
}
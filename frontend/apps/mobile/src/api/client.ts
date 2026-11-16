import axios, { AxiosError, type AxiosInstance, type InternalAxiosRequestConfig } from 'axios';
import { config } from '../constants/config';
import { secureStorage } from '../services/secureStorage';
import type { ApiErrorResponse, RefreshRequest, RefreshResponse } from './types';

let inMemoryAccessToken: string | null = null;
export function setAccessTokenInMemory(token: string | null) {
  inMemoryAccessToken = token;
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
  if (inMemoryAccessToken) cfg.headers.Authorization = `Bearer ${inMemoryAccessToken}`;
  return cfg;
});

// --- Single-flight token refresh -----------------------------------------

let refreshPromise: Promise<string> | null = null;

async function refreshAccessToken(): Promise<string> {
  const stored = await secureStorage.getTokens();
  if (!stored) throw new Error('No session');
  const deviceId = await secureStorage.getOrCreateDeviceId();
  // Backend RefreshRequest = { sessionId, refreshToken, deviceId } (all required)
  const body: RefreshRequest = {
    sessionId: stored.sessionId,
    refreshToken: stored.refreshToken,
    deviceId,
  };
  const { data } = await axios.post<RefreshResponse>(`${config.apiBaseUrl}/auth/refresh`, body, {
    timeout: 15_000,
  });
  inMemoryAccessToken = data.accessToken;
  await secureStorage.setTokens({
    accessToken: data.accessToken,
    refreshToken: data.refreshToken, // rotates on every refresh
    sessionId: stored.sessionId,
  });
  return data.accessToken;
}

/** Rotate tokens now (single-flight). Used after change-password so the JWT's firstLogin claim clears. */
export function refreshSession(): Promise<string> {
  refreshPromise ??= refreshAccessToken().finally(() => {
    refreshPromise = null;
  });
  return refreshPromise;
}

api.interceptors.response.use(
  (res) => res,
  async (error: AxiosError<ApiErrorResponse>) => {
    const original = error.config as (InternalAxiosRequestConfig & { _retried?: boolean }) | undefined;
    const url = original?.url ?? '';
    const isAuthCall = url.includes('/auth/login') || url.includes('/auth/refresh');

    if (error.response?.status === 401 && original && !original._retried && !isAuthCall) {
      original._retried = true;
      try {
        refreshPromise ??= refreshAccessToken().finally(() => {
          refreshPromise = null;
        });
        const newToken = await refreshPromise;
        original.headers.Authorization = `Bearer ${newToken}`;
        return api(original);
      } catch {
        await secureStorage.clearTokens();
        inMemoryAccessToken = null;
        onLogout?.();
      }
    }
    return Promise.reject(error);
  },
);

// --- Error normalization -------------------------------------------------

export interface NormalizedApiError {
  status: number;
  message: string;
  title?: string;
  fieldErrors?: Record<string, string>;
  correlationId?: string;
  retryAfterSeconds?: number;
  /** Present on 409 from /auth/login: another device holds the session. */
  existingSessionId?: string;
}

export function normalizeApiError(error: unknown): NormalizedApiError {
  if (axios.isAxiosError<ApiErrorResponse>(error)) {
    const res = error.response;
    if (res) {
      const body = res.data;
      const retryAfter = parseRetryAfter(res.headers?.['retry-after']);
      return {
        status: res.status,
        message: body?.detail ?? defaultMessageFor(res.status, retryAfter),
        title: body?.title,
        fieldErrors: body?.errors,
        correlationId: body?.correlationId,
        retryAfterSeconds: retryAfter,
        existingSessionId: body?.errors?.existingSessionId,
      };
    }
    return { status: 0, message: "You're offline or the server is unreachable." };
  }
  return { status: 0, message: 'Something went wrong. Please try again.' };
}

function parseRetryAfter(header: unknown): number | undefined {
  if (typeof header !== 'string') return undefined;
  const n = Number(header);
  return Number.isFinite(n) && n >= 0 ? n : undefined;
}

function defaultMessageFor(status: number, retryAfter?: number): string {
  switch (status) {
    case 400: return 'Please check the form and try again.';
    case 401: return 'Invalid credentials, or your session has expired.';
    case 403: return "You don't have permission to sign in. Contact support if this is wrong.";
    case 404: return 'Not found.';
    case 409: return 'That conflicts with an existing record.';
    case 410: return 'The election is closed.';
    case 423: return 'Your account is locked after too many failed attempts.';
    case 429:
      return retryAfter !== undefined
        ? `Too many requests. Try again in ${retryAfter} seconds.`
        : 'Too many requests. Please wait a moment and try again.';
    case 500: return 'Something went wrong on our side. Please try again.';
    case 503: return 'A required service is unavailable. Please try again in a moment.';
    default: return 'Something went wrong. Please try again.';
  }
}

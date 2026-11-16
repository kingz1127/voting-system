import { api } from './client';
import { secureStorage } from '../services/secureStorage';
import type { LoginRequest, LoginResponse, LogoutRequest } from './types';

export const authApi = {
  async login(payload: LoginRequest): Promise<LoginResponse> {
    const { data } = await api.post<LoginResponse>('/auth/login', payload);
    return data;
  },

  /** Idempotent on the server (204). Always clears local tokens. */
  async logout(): Promise<void> {
    const stored = await secureStorage.getTokens();
    try {
      if (stored) {
        const body: LogoutRequest = { sessionId: stored.sessionId, refreshToken: stored.refreshToken };
        await api.post('/auth/logout', body);
      }
    } finally {
      await secureStorage.clearTokens();
    }
  },
};

import type {
  AuthResponse,
  BiometricConfirmRequest,
  LoginRequest,
  RefreshRequest,
} from '@nv/shared';
import { api } from './client';

/**
 * Contract: docs/api-reference.md (Batch 11.3).
 * All three endpoints return the same AuthResponse shape.
 */
export const authApi = {
  async login(payload: LoginRequest): Promise<AuthResponse> {
    const { data } = await api.post<AuthResponse>('/auth/login', payload);
    return data;
  },

  /**
   * ASSUMPTION (Phase 2 blocker to confirm): `challengeToken ===
   * accessToken` from the login call when `biometricRequired: true`.
   */
  async confirmBiometric(payload: BiometricConfirmRequest): Promise<AuthResponse> {
    const { data } = await api.post<AuthResponse>(
      '/auth/login/biometric-confirm',
      payload,
    );
    return data;
  },

  async refresh(payload: RefreshRequest): Promise<AuthResponse> {
    const { data } = await api.post<AuthResponse>('/auth/refresh', payload);
    return data;
  },

  async logout(): Promise<void> {
    await api.post('/auth/logout');
  },
};
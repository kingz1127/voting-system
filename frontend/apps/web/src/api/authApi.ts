import type {
  AuthResponse,
  BiometricConfirmRequest,
  LoginRequest,
  RefreshRequest,
} from '@nv/shared';
import { api } from './client';

/**
 * Contract: docs/api-reference.md (Batch 11.3).
 *
 * `/auth/login`, `/auth/login/biometric-confirm`, and `/auth/refresh`
 * all return the SAME AuthResponse shape.
 */
export const authApi = {
  async login(payload: LoginRequest): Promise<AuthResponse> {
    const { data } = await api.post<AuthResponse>('/auth/login', payload);
    return data;
  },

  /**
   * ASSUMPTION: `challengeToken === accessToken` returned by login when
   * `biometricRequired: true`. If the backend returns a separate field,
   * update ONLY this file and store.ts. Verify with a real account.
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


    /**
   * POST /auth/otp/verify — public.
   * Used for: REGISTRATION, LOGIN, RECOVERY purposes.
   * Backend returns `{ verified: true }` on success, or
   * `{ verified: false, remainingAttempts: N }` on wrong code.
   */
  async verifyOtp(payload: {
    identifier: string;
    code: string;
    purpose: 'REGISTRATION' | 'LOGIN' | 'RECOVERY';
  }): Promise<{ verified: boolean; remainingAttempts?: number }> {
    const { data } = await api.post<{
      verified: boolean;
      remainingAttempts?: number;
    }>('/auth/otp/verify', payload);
    return data;
  },
};
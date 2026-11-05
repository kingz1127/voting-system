import type { AuthResponse, LoginRequest, RefreshRequest, RefreshResponse } from '@nv/shared';
import { api } from './client';

export interface VerifyOtpRequest {
  userId: string;
  code: string;
  purpose: 'REGISTRATION' | 'LOGIN' | 'RECOVERY' | string;
}

export interface ResendOtpRequest {
  userId: string;
  purpose: 'REGISTRATION' | 'LOGIN' | 'RECOVERY' | string;
}

export interface ResendOtpResponse {
  message: string;
}

export const authApi = {
  async login(payload: LoginRequest): Promise<AuthResponse> {
    const { data } = await api.post<AuthResponse>('/auth/login', {
      ...payload,
      forceLogout: payload.forceLogout ?? false,
    });
    return data;
  },

  async refresh(payload: RefreshRequest): Promise<RefreshResponse> {
    const { data } = await api.post<RefreshResponse>('/auth/refresh', payload);
    return data;
  },

  async logout(payload: { sessionId: string; refreshToken: string }): Promise<void> {
    await api.post('/auth/logout', payload);
  },

  /** POST /auth/otp/verify -> 204 on success */
  async verifyOtp(payload: VerifyOtpRequest): Promise<void> {
    await api.post('/auth/otp/verify', payload);
  },

  /** POST /auth/otp/resend -> 202 on success */
  async resendOtp(payload: ResendOtpRequest): Promise<ResendOtpResponse> {
    const { data } = await api.post<ResendOtpResponse>('/auth/otp/resend', payload);
    return data;
  },
};
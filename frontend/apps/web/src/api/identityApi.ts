import { api } from './client';

export interface IdentityRegistrationRequest {
  fullName: string;
  dateOfBirth: string; // YYYY-MM-DD
  stateOfOrigin: string;
  lgaOfOrigin: string;
  stateOfResidence: string;
  email: string;
  selfieRef: string;
}

export interface IdentityRegistrationResponse {
  id: string;
  appIdentityNumber: string;
  status: string;
  issuedAt: string;
}

export interface IdentityVerifyEmailRequest {
  appIdentityNumber: string;
  otp: string;
}

export interface IdentityVerifyEmailResponse {
  identityId: string;
  appIdentityNumber: string;
  status: string;
  emailVerifiedAt: string;
}

export const identityApi = {
  /** POST /identity/register */
  async register(payload: IdentityRegistrationRequest): Promise<IdentityRegistrationResponse> {
    const { data } = await api.post<IdentityRegistrationResponse>('/identity/register', payload);
    return data;
  },

  /** POST /identity/verify-email */
  async verifyEmail(payload: IdentityVerifyEmailRequest): Promise<IdentityVerifyEmailResponse> {
    const { data } = await api.post<IdentityVerifyEmailResponse>('/identity/verify-email', payload);
    return data;
  },

  /** POST /identity/{id}/resend-verification -> 202 on success */
  async resendVerification(id: string): Promise<{ message: string }> {
    const { data } = await api.post<{ message: string }>(`/identity/${id}/resend-verification`);
    return data;
  },
};
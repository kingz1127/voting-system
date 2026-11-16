import { api } from './client';
import type {
  IdentityEmailResendResponse,
  IdentityEmailVerificationRequest,
  IdentityEmailVerificationResponse,
  IdentityRegistrationRequest,
  IdentityRegistrationResponse,
  VoterProfileResponse,
  VoterRegistrationRequest,
} from './types.registration';

/** Registration sends an email (SMTP), so allow longer than the default 30s. */
const SLOW = { timeout: 45_000 };

export const registrationApi = {
  async registerIdentity(body: IdentityRegistrationRequest): Promise<IdentityRegistrationResponse> {
    const { data } = await api.post<IdentityRegistrationResponse>('/identity/register', body, SLOW);
    return data;
  },
  async registerVoter(body: VoterRegistrationRequest): Promise<VoterProfileResponse> {
    const { data } = await api.post<VoterProfileResponse>('/voters/register', body, SLOW);
    return data;
  },
  async verifyEmail(body: IdentityEmailVerificationRequest): Promise<IdentityEmailVerificationResponse> {
    const { data } = await api.post<IdentityEmailVerificationResponse>('/identity/verify-email', body);
    return data;
  },
  async resendVerification(identityId: string): Promise<IdentityEmailResendResponse> {
    const { data } = await api.post<IdentityEmailResendResponse>(`/identity/${identityId}/resend-verification`);
    return data;
  },
};

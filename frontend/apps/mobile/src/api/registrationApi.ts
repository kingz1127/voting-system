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
  /**
   * Multipart: form fields + the face photo as the "selfie" file part.
   * `photoUri` is the local file URI from the camera.
   */
  async registerVoter(body: VoterRegistrationRequest, photoUri: string): Promise<VoterProfileResponse> {
    const form = new FormData();
    (Object.entries(body) as [string, unknown][]).forEach(([k, v]) => {
      if (v !== undefined && v !== null && String(v).length > 0) form.append(k, String(v));
    });
    form.append('selfie', { uri: photoUri, name: 'selfie.jpg', type: 'image/jpeg' } as any);
    const { data } = await api.post<VoterProfileResponse>('/voters/register', form, {
      ...SLOW,
      headers: { 'Content-Type': 'multipart/form-data' },
    });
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
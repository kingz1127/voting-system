import { api } from './client';
import type {
  ChangePasswordRequest,
  RecoveryCompleteRequest,
  RecoveryCompleteResponse,
  RecoveryConfirmBiometricRequest,
  RecoveryConfirmOtpRequest,
  RecoveryStartRequest,
  RecoveryStartResponse,
} from './types.recovery';

export const recoveryApi = {
  async start(body: RecoveryStartRequest): Promise<RecoveryStartResponse> {
    const { data } = await api.post<RecoveryStartResponse>('/auth/recovery/start', body);
    return data;
  },
  async confirmOtp(body: RecoveryConfirmOtpRequest): Promise<void> {
    await api.post('/auth/recovery/confirm-otp', body);
  },
  async confirmBiometric(body: RecoveryConfirmBiometricRequest): Promise<void> {
    await api.post('/auth/recovery/confirm-biometric', body);
  },
  async complete(body: RecoveryCompleteRequest): Promise<RecoveryCompleteResponse> {
    const { data } = await api.post<RecoveryCompleteResponse>('/auth/recovery/complete', body);
    return data;
  },
};

export const passwordApi = {
  async change(body: ChangePasswordRequest): Promise<void> {
    await api.post('/auth/change-password', body);
  },
};

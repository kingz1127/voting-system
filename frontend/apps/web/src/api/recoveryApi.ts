import { api } from './client';

/**
 * Account Recovery — Swagger contract (auth-service).
 *
 * The web app intentionally does NOT call confirmBiometric — the
 * biometric challenge is a React Native-only capability. Web users are
 * shown a deep-link to the mobile app at that stage.
 *
 * Cooling-off: at least 24h. `complete` returns 409 until it has elapsed.
 */
export type RecoveryStage =
  | 'STARTED'
  | 'OTP_CONFIRMED'
  | 'BIOMETRIC_CONFIRMED'
  | 'COOLING_OFF'
  | 'COMPLETED';

export interface RecoveryStartResponse {
  recoveryId: string;
  stage: RecoveryStage | string;
  note: string;
}

export interface RecoveryCompleteResponse {
  userId: string;
  email: string;
  newDeviceId: string;
  message: string;
}

export const recoveryApi = {
  /**
   * POST /auth/recovery/start.
   * The backend returns 201 for a real account and, per the anti-
   * enumeration contract, returns 429 with the SAME body shape when
   * rate-limited. Callers must treat both identically (see
   * RecoveryStartPage) — never signal "email exists" vs "doesn't".
   */
  async start(payload: { email: string }): Promise<RecoveryStartResponse> {
    const { data } = await api.post<RecoveryStartResponse>(
      '/auth/recovery/start',
      payload,
    );
    return data;
  },

  /** POST /auth/recovery/confirm-otp → 204 on success. */
  async confirmOtp(payload: { recoveryId: string; otp: string }): Promise<void> {
    await api.post('/auth/recovery/confirm-otp', payload);
  },

  /**
   * POST /auth/recovery/confirm-biometric — DO NOT CALL FROM WEB.
   * Kept here so a future mobile-web port has the shape, but the web
   * recovery UI never invokes it. Enforced by convention, not by type.
   */
  async confirmBiometric(payload: {
    recoveryId: string;
    newDeviceId: string;
  }): Promise<void> {
    await api.post('/auth/recovery/confirm-biometric', payload);
  },

  /** POST /auth/recovery/complete → 200 with session info on success. */
  async complete(payload: {
    recoveryId: string;
    newPassword: string;
  }): Promise<RecoveryCompleteResponse> {
    const { data } = await api.post<RecoveryCompleteResponse>(
      '/auth/recovery/complete',
      payload,
    );
    return data;
  },
};
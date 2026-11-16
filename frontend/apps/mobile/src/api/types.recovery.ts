/** Exact mirrors of auth-service DTOs. Source: auth/dto/Recovery*.java, ChangePasswordRequest.java */

// POST /auth/recovery/start  (201)
export interface RecoveryStartRequest {
  email: string;
}
export interface RecoveryStartResponse {
  recoveryId: string; // UUID
  stage: string; // "REQUESTED"
  note: string;
}

// POST /auth/recovery/confirm-otp (204)
export interface RecoveryConfirmOtpRequest {
  recoveryId: string;
  otp: string; // 4-12 chars (OTP is 6 digits)
}

// POST /auth/recovery/confirm-biometric (204)
export interface RecoveryConfirmBiometricRequest {
  recoveryId: string;
  newDeviceId: string;
}

// POST /auth/recovery/complete (200)
export interface RecoveryCompleteRequest {
  recoveryId: string;
  newPassword: string; // 12-128 chars
}
export interface RecoveryCompleteResponse {
  userId: string;
  email: string;
  newDeviceId: string;
  message: string;
}

// POST /auth/change-password (204, authenticated)
export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string; // 12-128 chars
}

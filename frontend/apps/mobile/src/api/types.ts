/**
 * Exact mirrors of the auth-service DTOs (Java records).
 * Field names must not be changed. Source: auth/dto/*.java
 */
export type UserRole = 'SUPER_ADMIN' | 'ADMIN' | 'VOTER';

// POST /auth/login
// The backend (LoginRequest record) reads ONLY `loginId`: AIN, voter ID, email
// or admin username. Sending `voterId`/`username` fails validation with 400.
export interface LoginRequest {
  loginId: string;
  password: string;
  deviceId: string;
  forceLogout?: boolean;
}

export interface LoginResponse {
  accessToken: string;
  accessTokenExpiresAt: string; // ISO Instant
  refreshToken: string;
  sessionId: string; // UUID
  role: UserRole;
  requiresPasswordChange: boolean;
}

// POST /auth/refresh
export interface RefreshRequest {
  sessionId: string;
  refreshToken: string;
  deviceId: string;
}
export interface RefreshResponse {
  accessToken: string;
  accessTokenExpiresAt: string;
  refreshToken: string;
}

// POST /auth/logout (204)
export interface LogoutRequest {
  sessionId: string;
  refreshToken: string;
}

// Error body (com.votingapp.common.dto.ApiErrorResponse)
export interface ApiErrorResponse {
  type: string;
  title: string;
  status: number;
  detail: string;
  instance: string;
  timestamp: string;
  correlationId?: string;
  errors?: Record<string, string>; // field errors; 409 login adds existingSessionId
}
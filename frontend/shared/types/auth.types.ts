
export type LoginRequest =
  | { loginId: string; password: string; deviceId: string; forceLogout?: boolean }
  | { voterId: string; password: string; deviceId: string; forceLogout?: boolean }
  | { username: string; password: string; deviceId: string; forceLogout?: boolean };

export interface AuthResponse {
  accessToken: string;
  /** ISO 8601 date, not a duration */
  accessTokenExpiresAt: string;
  refreshToken: string;
  sessionId: string;
  role: 'SUPER_ADMIN' | 'ADMIN' | 'VOTER';
  requiresPasswordChange: boolean;
}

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

export interface AuthenticatedUser {
  id: string;
  role: 'SUPER_ADMIN' | 'ADMIN' | 'VOTER';
  sessionId: string;
  tokenExpiresAt: number;
  email?: string;
}
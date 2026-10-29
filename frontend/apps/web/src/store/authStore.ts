import { create } from 'zustand';
import type { AuthResponse, AuthenticatedUser } from '@nv/shared';
import { clearTokens, setTokens } from '../api/client';
import { decodeJwt } from '../api/jwt';

type AuthState = {
  user: AuthenticatedUser | null;
  /**
   * Set when biometricRequired: true. Holds the challenge token
   * (= accessToken from step 1). The user is NOT authenticated yet.
   */
  pendingChallengeToken: string | null;
  isAuthenticated: boolean;
  /**
   * Applies a login/biometric/refresh response. Returns 'SESSION' when
   * the user is now authenticated, 'BIOMETRIC_REQUIRED' when the caller
   * must complete the biometric step, or 'ERROR' if the JWT is missing
   * required claims.
   */
  applyAuthResponse: (res: AuthResponse) => 'SESSION' | 'BIOMETRIC_REQUIRED' | 'ERROR';
  logout: () => void;
  error: string | null;
};

export const useAuthStore = create<AuthState>((set) => ({
  user: null,
  pendingChallengeToken: null,
  isAuthenticated: false,
  error: null,

  applyAuthResponse: (res) => {
    if (res.biometricRequired) {
      set({
        user: null,
        pendingChallengeToken: res.accessToken,
        isAuthenticated: false,
        error: null,
      });
      return 'BIOMETRIC_REQUIRED';
    }

    try {
      const user = decodeJwt(res.accessToken);
      setTokens({ accessToken: res.accessToken, refreshToken: res.refreshToken });
      set({
        user,
        pendingChallengeToken: null,
        isAuthenticated: true,
        error: null,
      });
      return 'SESSION';
    } catch (e) {
      // JWT malformed or missing claims — don't half-login the user.
      clearTokens();
      set({
        user: null,
        pendingChallengeToken: null,
        isAuthenticated: false,
        error: e instanceof Error ? e.message : 'Failed to read session token.',
      });
      return 'ERROR';
    }
  },

  logout: () => {
    clearTokens();
    set({
      user: null,
      pendingChallengeToken: null,
      isAuthenticated: false,
      error: null,
    });
  },
}));
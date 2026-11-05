import { create } from 'zustand';
import type { AuthResponse, AuthenticatedUser } from '@nv/shared';
import { clearTokens, setTokens } from '../api/client';
import { decodeJwt } from '../api/jwt';

type AuthState = {
  user: (AuthenticatedUser & { email?: string; subRole?: 'SUPPORT' | 'ADMIN' }) | null;
  requiresPasswordChange: boolean;
  isAuthenticated: boolean;
  applyLogin: (res: AuthResponse, email?: string, subRole?: 'SUPPORT' | 'ADMIN') => void;
  setSubRole: (subRole: 'SUPPORT' | 'ADMIN') => void;
  logout: () => void;
  setRequiresPasswordChange: (v: boolean) => void;
};

export const useAuthStore = create<AuthState>((set) => ({
  user: null,
  requiresPasswordChange: false,
  isAuthenticated: false,

  applyLogin: (res, email, subRole) => {
    setTokens({
      accessToken: res.accessToken,
      refreshToken: res.refreshToken,
      sessionId: res.sessionId,
    });
    const claims = decodeJwt(res.accessToken);
    const expiresAtSeconds = Math.floor(
      new Date(res.accessTokenExpiresAt).getTime() / 1000,
    );

    const initialSubRole =
      subRole ||
      (localStorage.getItem('nv.user.subRole') as 'SUPPORT' | 'ADMIN') ||
      (email?.toLowerCase().includes('support') ? 'SUPPORT' : 'ADMIN');

    if (initialSubRole) {
      localStorage.setItem('nv.user.subRole', initialSubRole);
    }

    set({
      user: {
        id: claims.id,
        role: res.role,
        sessionId: res.sessionId,
        tokenExpiresAt: expiresAtSeconds,
        email: email ? email.toLowerCase().trim() : undefined,
        subRole: initialSubRole,
      },
      requiresPasswordChange: res.requiresPasswordChange,
      isAuthenticated: true,
    });
  },

  setSubRole: (subRole) => {
    localStorage.setItem('nv.user.subRole', subRole);
    set((state) => ({
      user: state.user ? { ...state.user, subRole } : null,
    }));
  },

  logout: () => {
    clearTokens();
    localStorage.removeItem('nv.user.subRole');
    set({ user: null, requiresPasswordChange: false, isAuthenticated: false });
  },

  setRequiresPasswordChange: (v) => set({ requiresPasswordChange: v }),
}));
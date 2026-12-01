import { createSlice, type PayloadAction } from '@reduxjs/toolkit';
import type { AuthenticatedUser } from '@nv/shared';

export interface AuthUser {
  sub: string;
  role: string;
  fullName?: string;
  email?: string;
  exp?: number;
}

export interface AuthState {
  user: AuthenticatedUser | null;
  pendingChallengeToken: string | null;
  isAuthenticated: boolean;
  /** True when login returned requiresPasswordChange: app is gated to ChangePassword. */
  mustChangePassword: boolean;
  error: string | null;
}

const initialState: AuthState = {
  user: null,
  pendingChallengeToken: null,
  isAuthenticated: false,
  mustChangePassword: false,
  error: null,
};

const authSlice = createSlice({
  name: 'auth',
  initialState,
  reducers: {
    challengeIssued(state, action: PayloadAction<string>) {
      state.pendingChallengeToken = action.payload;
      state.isAuthenticated = false;
      state.user = null;
      state.error = null;
    },
    sessionStarted(state, action: PayloadAction<AuthenticatedUser>) {
      state.user = action.payload;
      state.pendingChallengeToken = null;
      state.isAuthenticated = true;
      state.error = null;
    },
    mustChangePasswordSet(state, action: PayloadAction<boolean>) {
      state.mustChangePassword = action.payload;
    },
    sessionError(state, action: PayloadAction<string>) {
      state.user = null;
      state.pendingChallengeToken = null;
      state.isAuthenticated = false;
      state.mustChangePassword = false;
      state.error = action.payload;
    },
    loggedOut() {
      return initialState;
    },
  },
});

export const { challengeIssued, sessionStarted, mustChangePasswordSet, sessionError, loggedOut } = authSlice.actions;
export const authReducer = authSlice.reducer;

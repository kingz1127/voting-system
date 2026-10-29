import { createSlice, type PayloadAction } from '@reduxjs/toolkit';
import type { AuthenticatedUser } from '@nv/shared';

export interface AuthState {
  user: AuthenticatedUser | null;
  pendingChallengeToken: string | null;
  isAuthenticated: boolean;
  /** Populated if the JWT could not be decoded after a successful API call */
  error: string | null;
}

const initialState: AuthState = {
  user: null,
  pendingChallengeToken: null,
  isAuthenticated: false,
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
    sessionError(state, action: PayloadAction<string>) {
      state.user = null;
      state.pendingChallengeToken = null;
      state.isAuthenticated = false;
      state.error = action.payload;
    },
    loggedOut() {
      return initialState;
    },
  },
});

export const { challengeIssued, sessionStarted, sessionError, loggedOut } = authSlice.actions;
export const authReducer = authSlice.reducer;
import React from 'react';
import { render, screen, fireEvent, waitFor } from '@testing-library/react-native';
import { Provider } from 'react-redux';
import { configureStore } from '@reduxjs/toolkit';
import { authReducer } from '../../store/authSlice';
import { VoterLoginScreen } from './VoterLoginScreen';
import { authApi } from '../../api/authApi';

jest.mock('../../api/authApi', () => ({
  authApi: { login: jest.fn() },
}));
jest.mock('../../services/secureStorage', () => ({
  secureStorage: {
    setTokens: jest.fn().mockResolvedValue(undefined),
    getTokens: jest.fn().mockResolvedValue(null),
    clearTokens: jest.fn().mockResolvedValue(undefined),
    getOrCreateDeviceId: jest.fn().mockResolvedValue('mobile-test-device'),
  },
}));

function fakeJwt(payload: Record<string, unknown>): string {
  const b64 = (o: unknown) =>
    Buffer.from(JSON.stringify(o))
      .toString('base64')
      .replace(/=+$/, '')
      .replace(/\+/g, '-')
      .replace(/\//g, '_');
  return `${b64({ alg: 'HS256', typ: 'JWT' })}.${b64(payload)}.sig`;
}

const navigation = { navigate: jest.fn(), goBack: jest.fn() } as never;
const route = { key: 'VoterLogin', name: 'VoterLogin' as const, params: undefined };

function renderScreen() {
  const store = configureStore({ reducer: { auth: authReducer } });
  return render(
    <Provider store={store}>
      <VoterLoginScreen navigation={navigation} route={route} />
    </Provider>,
  );
}

describe('VoterLoginScreen', () => {
  beforeEach(() => jest.clearAllMocks());

  it('shows validation errors for empty fields', async () => {
    renderScreen();
    fireEvent.press(screen.getByLabelText('Sign in as voter'));
    expect(await screen.findByText(/enter your voter id/i)).toBeTruthy();
    expect(screen.getByText(/enter your password/i)).toBeTruthy();
    expect(authApi.login).not.toHaveBeenCalled();
  });

  it('always sends voterId, never username', async () => {
    (authApi.login as jest.Mock).mockResolvedValueOnce({
      accessToken: fakeJwt({ sub: 'u1', role: 'VOTER', exp: Math.floor(Date.now() / 1000) + 600 }),
      refreshToken: 'r1',
      expiresIn: 900,
      biometricRequired: false,
    });

    renderScreen();
    fireEvent.changeText(screen.getByLabelText(/voter id/i), 'VTR-2026-X1Y2Z3');
    fireEvent.changeText(screen.getByLabelText(/^password$/i), 'pw');
    fireEvent.press(screen.getByLabelText('Sign in as voter'));

    await waitFor(() => expect(authApi.login).toHaveBeenCalledTimes(1));
    expect(authApi.login).toHaveBeenCalledWith({
      voterId: 'VTR-2026-X1Y2Z3',
      password: 'pw',
      deviceId: 'mobile-test-device',
    });
  });

  it('refuses a non-VOTER token on the voter screen', async () => {
    (authApi.login as jest.Mock).mockResolvedValueOnce({
      accessToken: fakeJwt({ sub: 'u2', role: 'ADMIN', exp: Math.floor(Date.now() / 1000) + 600 }),
      refreshToken: 'r2',
      expiresIn: 900,
      biometricRequired: false,
    });

    renderScreen();
    fireEvent.changeText(screen.getByLabelText(/voter id/i), 'VTR-2026-X1Y2Z3');
    fireEvent.changeText(screen.getByLabelText(/^password$/i), 'pw');
    fireEvent.press(screen.getByLabelText('Sign in as voter'));

    expect(
      await screen.findByText(/not a voter account/i),
    ).toBeTruthy();
  });
});
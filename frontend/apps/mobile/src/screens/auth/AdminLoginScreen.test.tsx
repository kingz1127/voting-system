import React from 'react';
import { render, screen, fireEvent, waitFor } from '@testing-library/react-native';
import { Provider } from 'react-redux';
import { configureStore } from '@reduxjs/toolkit';
import { authReducer } from '../../store/authSlice';
import { AdminLoginScreen } from './AdminLoginScreen';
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
const route = { key: 'AdminLogin', name: 'AdminLogin' as const, params: undefined };

function renderScreen() {
  const store = configureStore({ reducer: { auth: authReducer } });
  return render(
    <Provider store={store}>
      <AdminLoginScreen navigation={navigation} route={route} />
    </Provider>,
  );
}

describe('AdminLoginScreen', () => {
  beforeEach(() => jest.clearAllMocks());

  it('shows validation errors for empty fields', async () => {
    renderScreen();
    fireEvent.press(screen.getByLabelText('Sign in as admin'));
    expect(await screen.findByText(/enter your admin username/i)).toBeTruthy();
    expect(screen.getByText(/enter your password/i)).toBeTruthy();
    expect(authApi.login).not.toHaveBeenCalled();
  });

  it('always sends username, never voterId', async () => {
    (authApi.login as jest.Mock).mockResolvedValueOnce({
      accessToken: fakeJwt({ sub: 'u2', role: 'SUPER_ADMIN', exp: Math.floor(Date.now() / 1000) + 600 }),
      refreshToken: 'r2',
      expiresIn: 900,
      biometricRequired: false,
    });

    renderScreen();
    fireEvent.changeText(screen.getByLabelText(/admin username/i), 'superadmin');
    fireEvent.changeText(screen.getByLabelText(/^password$/i), 'pw');
    fireEvent.press(screen.getByLabelText('Sign in as admin'));

    await waitFor(() => expect(authApi.login).toHaveBeenCalledTimes(1));
    expect(authApi.login).toHaveBeenCalledWith({
      username: 'superadmin',
      password: 'pw',
      deviceId: 'mobile-test-device',
    });
  });

  it('refuses a non-admin token on the admin screen', async () => {
    (authApi.login as jest.Mock).mockResolvedValueOnce({
      accessToken: fakeJwt({ sub: 'u1', role: 'VOTER', exp: Math.floor(Date.now() / 1000) + 600 }),
      refreshToken: 'r1',
      expiresIn: 900,
      biometricRequired: false,
    });

    renderScreen();
    fireEvent.changeText(screen.getByLabelText(/admin username/i), 'superadmin');
    fireEvent.changeText(screen.getByLabelText(/^password$/i), 'pw');
    fireEvent.press(screen.getByLabelText('Sign in as admin'));

    expect(
      await screen.findByText(/not an administrator account/i),
    ).toBeTruthy();
  });
});
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { LoginPage } from './LoginPage';
import { useAuthStore } from '../store/authStore';

vi.mock('../api/authApi', () => ({
  authApi: { login: vi.fn() },
}));
vi.mock('../services/deviceId', () => ({
  getDeviceId: () => 'test-device-id',
}));

import { authApi } from '../api/authApi';

function fakeJwt(payload: Record<string, unknown>): string {
  const b64 = (o: unknown) =>
    btoa(JSON.stringify(o)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  return `${b64({ alg: 'HS256', typ: 'JWT' })}.${b64(payload)}.sig`;
}

function renderLogin() {
  return render(
    <MemoryRouter>
      <LoginPage />
    </MemoryRouter>,
  );
}

describe('LoginPage (voter)', () => {
  beforeEach(() => {
    vi.mocked(authApi.login).mockReset();
    useAuthStore.getState().logout();
  });

  it('shows validation errors when fields are empty', async () => {
    renderLogin();
    await userEvent.click(screen.getByRole('button', { name: /sign in as voter/i }));
    expect(await screen.findByText(/enter your voter id/i)).toBeInTheDocument();
    expect(screen.getByText(/enter your password/i)).toBeInTheDocument();
    expect(authApi.login).not.toHaveBeenCalled();
  });

  it('always sends loginId (never the old voterId field)', async () => {
    vi.mocked(authApi.login as any).mockResolvedValueOnce({
      accessToken: fakeJwt({ sub: 'u2', role: 'VOTER', exp: Math.floor(Date.now() / 1000) + 600 }),
      accessTokenExpiresAt: '2027-01-01T00:00:00Z',
      refreshToken: 'r2',
      sessionId: 's1',
      role: 'VOTER',
      requiresPasswordChange: false,
    });

    renderLogin();
    await userEvent.type(screen.getByLabelText(/voter id/i), 'VTR-2026-X1Y2Z3');
    await userEvent.type(screen.getByLabelText(/^password$/i), 'pw');
    await userEvent.click(screen.getByRole('button', { name: /sign in as voter/i }));

    await waitFor(() => expect(authApi.login).toHaveBeenCalledTimes(1));
    expect(authApi.login).toHaveBeenCalledWith({
      loginId: 'VTR-2026-X1Y2Z3',
      password: 'pw',
      deviceId: 'test-device-id',
      forceLogout: true,
    });
  });

  it('links to registration and recovery', () => {
    renderLogin();
    expect(screen.getByRole('link', { name: /apply to register/i })).toHaveAttribute('href', '/register');
    expect(screen.getByRole('link', { name: /recover your account/i })).toHaveAttribute('href', '/recovery');
  });

  it('renders the disclaimer', () => {
    renderLogin();
    expect(
      screen.getByRole('note', { name: /project disclaimer/i }),
    ).toBeInTheDocument();
  });
});
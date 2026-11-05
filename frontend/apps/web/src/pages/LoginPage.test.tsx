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

  it('always sends voterId, never username', async () => {
    vi.mocked(authApi.login as any).mockResolvedValueOnce({
  accessToken: fakeJwt({ sub: 'u2', role: 'SUPER_ADMIN', exp: Math.floor(Date.now() / 1000) + 600 }),
  accessTokenExpiresAt: '2027-01-01T00:00:00Z',
  refreshToken: 'r2',
  sessionId: 's1',
  role: 'SUPER_ADMIN',
  requiresPasswordChange: false,
});

    renderLogin();
    await userEvent.type(screen.getByLabelText(/voter id/i), 'VTR-2026-X1Y2Z3');
    await userEvent.type(screen.getByLabelText(/^password$/i), 'pw');
    await userEvent.click(screen.getByRole('button', { name: /sign in as voter/i }));

    await waitFor(() => expect(authApi.login).toHaveBeenCalledTimes(1));
    expect(authApi.login).toHaveBeenCalledWith({
      voterId: 'VTR-2026-X1Y2Z3',
      password: 'pw',
      deviceId: 'test-device-id',
    });
  });

  it('links to the admin login page', () => {
    renderLogin();
    const link = screen.getByRole('link', { name: /sign in here/i });
    expect(link).toHaveAttribute('href', '/admin/login');
  });

  it('renders the disclaimer', () => {
    renderLogin();
    expect(
      screen.getByRole('note', { name: /project disclaimer/i }),
    ).toBeInTheDocument();
  });
});
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AdminLoginPage } from './AdminLoginPage';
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

function renderPage() {
  return render(
    <MemoryRouter>
      <AdminLoginPage />
    </MemoryRouter>,
  );
}

describe('AdminLoginPage', () => {
  beforeEach(() => {
    vi.mocked(authApi.login).mockReset();
    useAuthStore.getState().logout();
  });

  it('shows validation errors when fields are empty', async () => {
    renderPage();
    await userEvent.click(screen.getByRole('button', { name: /sign in to workspace/i }));
    expect(await screen.findByText(/enter your email or login id/i)).toBeInTheDocument();
    expect(screen.getByText(/enter your password/i)).toBeInTheDocument();
    expect(authApi.login).not.toHaveBeenCalled();
  });

  it('always sends loginId (never the old username field)', async () => {
    vi.mocked(authApi.login as any).mockResolvedValueOnce({
      accessToken: fakeJwt({ sub: 'u2', role: 'SUPER_ADMIN', exp: Math.floor(Date.now() / 1000) + 600 }),
      accessTokenExpiresAt: '2027-01-01T00:00:00Z',
      refreshToken: 'r2',
      sessionId: 's1',
      role: 'SUPER_ADMIN',
      requiresPasswordChange: false,
    });

    renderPage();
    await userEvent.type(screen.getByLabelText(/email or login id/i), 'superadmin');
    await userEvent.type(screen.getByLabelText(/^password$/i), 'pw');
    await userEvent.click(screen.getByRole('button', { name: /sign in to workspace/i }));

    await waitFor(() => expect(authApi.login).toHaveBeenCalledTimes(1));
    expect(authApi.login).toHaveBeenCalledWith(
      expect.objectContaining({
        loginId: 'superadmin',
        password: 'pw',
        deviceId: 'test-device-id',
      }),
    );
  });

  it('surfaces backend detail on 403 (pending verification)', async () => {
    vi.mocked(authApi.login).mockRejectedValueOnce({
      isAxiosError: true,
      response: {
        status: 403,
        headers: {},
        data: {
          type: 'about:blank',
          title: 'Forbidden',
          status: 403,
          detail: 'Account pending verification. Contact support.',
          instance: '/auth/login',
          timestamp: '2026-10-25T14:32:00Z',
          correlationId: 'abc',
          errors: {},
        },
      },
    });

    renderPage();
    await userEvent.type(screen.getByLabelText(/email or login id/i), 'pending-admin');
    await userEvent.type(screen.getByLabelText(/^password$/i), 'pw');
    await userEvent.click(screen.getByRole('button', { name: /sign in to workspace/i }));

    expect(
      await screen.findByText(/account pending verification/i),
    ).toBeInTheDocument();
  });

  it('links back to voter sign in', () => {
    renderPage();
    const link = screen.getByRole('link', { name: /back to voter sign in/i });
    expect(link).toHaveAttribute('href', '/login');
  });
});
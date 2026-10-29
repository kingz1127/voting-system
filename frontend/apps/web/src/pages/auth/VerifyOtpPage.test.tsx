import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { VerifyOtpPage } from './VerifyOtpPage';

vi.mock('../../api/authApi', () => ({
  authApi: { verifyOtp: vi.fn() },
}));

import { authApi } from '../../api/authApi';

function renderPage(initial = '/auth/verify-otp?identifier=adaeze@example.com&purpose=REGISTRATION') {
  return render(
    <MemoryRouter initialEntries={[initial]}>
      <VerifyOtpPage />
    </MemoryRouter>,
  );
}

describe('VerifyOtpPage', () => {
  beforeEach(() => vi.mocked(authApi.verifyOtp).mockReset());

  it('prefills the identifier from the query string', () => {
    renderPage();
    expect(screen.getByLabelText(/email address/i)).toHaveValue('adaeze@example.com');
  });

  it('rejects a malformed code without calling the API', async () => {
    renderPage();
    await userEvent.type(screen.getByLabelText(/6-digit code/i), '12');
    await userEvent.click(screen.getByRole('button', { name: /verify code/i }));
    expect(await screen.findByText(/enter the 6-digit code/i)).toBeInTheDocument();
    expect(authApi.verifyOtp).not.toHaveBeenCalled();
  });

  it('surfaces remaining attempts on a wrong code', async () => {
    vi.mocked(authApi.verifyOtp).mockResolvedValueOnce({
      verified: false,
      remainingAttempts: 2,
    });
    renderPage();
    await userEvent.type(screen.getByLabelText(/6-digit code/i), '000000');
    await userEvent.click(screen.getByRole('button', { name: /verify code/i }));
    expect(await screen.findByText(/2 attempts remaining/i)).toBeInTheDocument();
  });

  it('shows a generic error on 400', async () => {
    vi.mocked(authApi.verifyOtp).mockRejectedValueOnce({
      isAxiosError: true,
      response: {
        status: 400,
        headers: {},
        data: {
          type: 'about:blank',
          title: 'Bad Request',
          status: 400,
          detail: 'Code expired',
          instance: '/auth/otp/verify',
          timestamp: '',
          correlationId: 'x',
          errors: {},
        },
      },
    });
    renderPage();
    await userEvent.type(screen.getByLabelText(/6-digit code/i), '123456');
    await userEvent.click(screen.getByRole('button', { name: /verify code/i }));
    expect(await screen.findByText(/code expired/i)).toBeInTheDocument();
  });
});
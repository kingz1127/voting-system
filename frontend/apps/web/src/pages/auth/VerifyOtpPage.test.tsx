import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { VerifyOtpPage } from './VerifyOtpPage';

vi.mock('../../api/authApi', () => ({
  authApi: { verifyOtp: vi.fn(), resendOtp: vi.fn() },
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

  it('renders the verification code field', () => {
    renderPage();
    expect(screen.getByLabelText(/6-digit verification code/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /verify code/i })).toBeInTheDocument();
  });

  it('rejects a malformed code without calling the API', async () => {
    renderPage();
    await userEvent.type(screen.getByLabelText(/6-digit verification code/i), '12');
    await userEvent.click(screen.getByRole('button', { name: /verify code/i }));
    expect(await screen.findByText(/enter the 6-digit code/i)).toBeInTheDocument();
    expect(authApi.verifyOtp).not.toHaveBeenCalled();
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
    await userEvent.type(screen.getByLabelText(/6-digit verification code/i), '123456');
    await userEvent.click(screen.getByRole('button', { name: /verify code/i }));
    expect(await screen.findByText(/code expired/i)).toBeInTheDocument();
  });
});
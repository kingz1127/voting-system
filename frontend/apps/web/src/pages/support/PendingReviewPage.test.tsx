import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { PendingReviewPage } from './PendingReviewPage';
import { useAuthStore } from '../../store/authStore';
import type { AuthenticatedUser } from '@nv/shared';

vi.mock('../../api/voterApi', () => ({
  voterApi: { listPendingReview: vi.fn(), decide: vi.fn(), me: vi.fn() },
}));

import { voterApi } from '../../api/voterApi';

function setUser(role: AuthenticatedUser['role'] | null) {
  if (!role) {
    useAuthStore.getState().logout();
    return;
  }
  useAuthStore.setState({
    user: { id: 'u1', role, tokenExpiresAt: Math.floor(Date.now() / 1000) + 600, sessionId: 's1' },
    isAuthenticated: true,
    requiresPasswordChange: false,
  });
}

function renderPage() {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>
        <PendingReviewPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('PendingReviewPage', () => {
  beforeEach(() => {
    vi.mocked(voterApi.listPendingReview).mockReset();
    useAuthStore.getState().logout();
  });

  it('denies access to a VOTER', () => {
    setUser('VOTER');
    renderPage();
    expect(screen.getByText(/access denied/i)).toBeInTheDocument();
  });

  it('shows the empty state when the queue is clear', async () => {
    setUser('ADMIN');
    vi.mocked(voterApi.listPendingReview).mockResolvedValueOnce({
      content: [],
      totalElements: 0,
      totalPages: 0,
    });
    renderPage();
    expect(await screen.findByText(/no applications pending/i)).toBeInTheDocument();
  });

  it('renders queue rows with a review link', async () => {
    setUser('SUPER_ADMIN');
    vi.mocked(voterApi.listPendingReview).mockResolvedValueOnce({
      content: [
        {
          id: 'row-1',
          appIdentityNumber: 'AIN-2026-A1B2C3D4',
          registeredState: 'LAGOS',
          verificationStatus: 'PENDING_VERIFICATION',
          submittedAt: '2026-10-25T14:32:00Z',
        },
      ],
      totalElements: 1,
      totalPages: 1,
    });
    renderPage();
    expect(await screen.findByText('AIN-2026-A1B2C3D4')).toBeInTheDocument();
    const link = screen.getByRole('link', { name: /review/i });
    expect(link).toHaveAttribute('href', '/support/review/row-1');
  });

  it('surfaces the backend error message', async () => {
    setUser('ADMIN');
    vi.mocked(voterApi.listPendingReview).mockRejectedValueOnce({
      isAxiosError: true,
      response: {
        status: 503,
        headers: {},
        data: {
          type: 'about:blank',
          title: 'Unavailable',
          status: 503,
          detail: 'Auth service unreachable',
          instance: '/voters/pending-review',
          timestamp: '',
          correlationId: 'abc-123',
          errors: {},
        },
      },
    });
    renderPage();
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(/auth service unreachable/i);
    });
  });
});
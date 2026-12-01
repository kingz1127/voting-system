import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { AdminDashboardPage } from './AdminDashboardPage';
import { useAuthStore } from '../../store/authStore';

vi.mock('../../api/electionApi', () => ({ electionApi: { listCycles: vi.fn() } }));
vi.mock('../../api/voterApi', () => ({
  voterApi: { listPendingReview: vi.fn(), decide: vi.fn(), me: vi.fn() },
}));

import { electionApi } from '../../api/electionApi';
import { voterApi } from '../../api/voterApi';

function renderPage() {
  useAuthStore.setState({
    user: { id: 'u1', role: 'ADMIN', tokenExpiresAt: Math.floor(Date.now() / 1000) + 600, sessionId: 's1' },
    isAuthenticated: true,
    requiresPasswordChange: false,
  });
  vi.mocked(electionApi.listCycles).mockResolvedValue([
    { id: 'c1', year: 2027, startDateTime: '', endDateTime: '2027-01-02T00:00:00Z', status: 'ACTIVE' },
  ]);
  vi.mocked(voterApi.listPendingReview).mockResolvedValue({
    content: [],
    totalElements: 7,
    totalPages: 1,
  });
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>
        <AdminDashboardPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('AdminDashboardPage', () => {
  it('shows the live pending count', async () => {
    renderPage();
    expect(await screen.findByText('7')).toBeInTheDocument();
  });

  it('shows the active election year and close date', async () => {
    renderPage();
    expect(await screen.findByText(/2027\s*Cycle/i)).toBeInTheDocument();
    expect(screen.getByText(/closes:/i)).toBeInTheDocument();
  });
});
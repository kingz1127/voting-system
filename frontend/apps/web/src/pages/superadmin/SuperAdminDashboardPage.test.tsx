import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { SuperAdminDashboardPage } from './SuperAdminDashboardPage';
import { useAuthStore } from '../../store/authStore';

vi.mock('../../api/electionApi', () => ({
  electionApi: { listCycles: vi.fn() },
}));
vi.mock('../../api/voterApi', () => ({
  voterApi: { listPendingReview: vi.fn(), decide: vi.fn(), me: vi.fn() },
}));
vi.mock('../../api/auditApi', () => ({
  auditApi: { list: vi.fn() },
}));

import { electionApi } from '../../api/electionApi';
import { voterApi } from '../../api/voterApi';
import { auditApi } from '../../api/auditApi';

function setup() {
  useAuthStore.setState({
    user: { id: 'u1', role: 'SUPER_ADMIN', tokenExpiresAt: Math.floor(Date.now() / 1000) + 600, sessionId: 's1' },
    isAuthenticated: true,
    requiresPasswordChange: false,
  });
  vi.mocked(electionApi.listCycles).mockResolvedValue([]);
  vi.mocked(voterApi.listPendingReview).mockResolvedValue({ content: [], totalElements: 0, totalPages: 0 });
  vi.mocked(auditApi.list).mockResolvedValue({ content: [], totalElements: 0, totalPages: 0 });
}

function renderPage() {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>
        <SuperAdminDashboardPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('SuperAdminDashboardPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setup();
  });

  it('never shows a turnout of "0" (backend votedCount is unimplemented)', async () => {
    renderPage();
    // Wait for page to settle
    await screen.findByText(/system overview/i);
    // The turnout card must say "not available", not show a number.
    expect(screen.getByText(/not available/i)).toBeInTheDocument();
    expect(screen.queryByText(/^0$/)).toBeNull();
  });

  it('renders the audit section with an empty state', async () => {
    renderPage();
    expect(await screen.findByText(/no audit events yet/i)).toBeInTheDocument();
  });
});
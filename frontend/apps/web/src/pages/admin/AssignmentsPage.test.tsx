import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { AssignmentsPage } from './AssignmentsPage';
import { useAuthStore } from '../../store/authStore';

vi.mock('../../api/adminApi', () => ({
  adminApi: { assignmentsFor: vi.fn(), createAssignment: vi.fn(), deleteAssignment: vi.fn() },
}));

import { adminApi } from '../../api/adminApi';

function renderPage() {
  useAuthStore.setState({
    user: { id: 'admin-uuid', role: 'ADMIN', tokenExpiresAt: Math.floor(Date.now() / 1000) + 600, sessionId: 's1' },
    isAuthenticated: true,
    requiresPasswordChange: false,
  });
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>
        <AssignmentsPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('AssignmentsPage', () => {
  beforeEach(() => vi.clearAllMocks());

  it('shows the empty state when the admin has no assignments', async () => {
    vi.mocked(adminApi.assignmentsFor).mockResolvedValueOnce([]);
    renderPage();
    expect(await screen.findByText(/no assignments yet/i)).toBeInTheDocument();
  });

  it('lists existing assignments', async () => {
    vi.mocked(adminApi.assignmentsFor).mockResolvedValueOnce([
      { id: 'a1', adminId: 'admin-uuid', scopeType: 'OFFICE', scopeValue: 'office-uuid' },
      { id: 'a2', adminId: 'admin-uuid', scopeType: 'JURISDICTION', scopeValue: 'LAGOS:IKEJA' },
    ]);
    renderPage();
    expect(await screen.findByText('office-uuid')).toBeInTheDocument();
    expect(screen.getByText('LAGOS:IKEJA')).toBeInTheDocument();
  });
});
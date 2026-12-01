import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { AdminListPage } from './AdminListPage';
import { useAuthStore } from '../../store/authStore';

vi.mock('../../api/adminUsersApi', () => ({
  adminUsersApi: {
    list: vi.fn(),
    invite: vi.fn(),
    suspend: vi.fn(),
    reactivate: vi.fn(),
  },
}));
vi.mock('../../api/adminApi', () => ({
  adminApi: { assignmentsFor: vi.fn(), createAssignment: vi.fn(), deleteAssignment: vi.fn() },
}));
vi.mock('../../api/electionApi', () => ({
  electionApi: { listCycles: vi.fn(), listOffices: vi.fn() },
}));

import { adminUsersApi } from '../../api/adminUsersApi';
import { electionApi } from '../../api/electionApi';

function renderPage(role: 'ADMIN' | 'SUPER_ADMIN') {
  useAuthStore.setState({
    user: { id: 'sa-uuid', role, tokenExpiresAt: Math.floor(Date.now() / 1000) + 600, sessionId: 's1' },
    isAuthenticated: true,
    requiresPasswordChange: false,
  });
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>
        <AdminListPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('AdminListPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(electionApi.listCycles).mockResolvedValue([]);
    vi.mocked(electionApi.listOffices).mockResolvedValue([]);
  });

  it('denies non-SUPER_ADMIN roles', () => {
    renderPage('ADMIN');
    expect(screen.getByText(/access denied/i)).toBeInTheDocument();
  });

  it('shows empty state when no accounts exist', async () => {
    vi.mocked(adminUsersApi.list).mockResolvedValueOnce([]);
    renderPage('SUPER_ADMIN');
    expect(await screen.findByText(/no accounts found/i)).toBeInTheDocument();
  });

  it('lists admin accounts returned by adminUsersApi', async () => {
    vi.mocked(adminUsersApi.list).mockResolvedValueOnce([
      {
        userId: 'admin-uuid',
        loginId: 'admin1',
        email: 'admin@example.com',
        status: 'ACTIVE',
        firstLoginCompleted: true,
        activeScopes: [
          {
            assignmentId: 'a1',
            scopeType: 'OFFICE',
            scopeValue: 'office-uuid',
            assignedAt: '2026-10-25T00:00:00Z',
          },
        ],
        createdAt: '2026-10-25T00:00:00Z',
        updatedAt: '2026-10-25T00:00:00Z',
      },
    ]);
    renderPage('SUPER_ADMIN');
    expect(await screen.findByText('admin@example.com')).toBeInTheDocument();
  });
});
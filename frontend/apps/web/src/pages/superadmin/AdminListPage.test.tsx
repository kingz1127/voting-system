import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { AdminListPage } from './AdminListPage';
import { useAuthStore } from '../../store/authStore';

vi.mock('../../api/adminApi', () => ({
  adminApi: { assignmentsFor: vi.fn(), createAssignment: vi.fn(), deleteAssignment: vi.fn() },
}));
vi.mock('../../api/auditApi', () => ({
  auditApi: { list: vi.fn() },
}));
vi.mock('../../api/electionApi', () => ({
  electionApi: { listCycles: vi.fn(), listOffices: vi.fn() },
}));

import { auditApi } from '../../api/auditApi';
import { electionApi } from '../../api/electionApi';
import { adminApi } from '../../api/adminApi';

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

  it('shows "no admins yet" when the audit log has no ADMIN_ASSIGNED entries', async () => {
    vi.mocked(auditApi.list).mockResolvedValueOnce({ content: [], totalElements: 0, totalPages: 0 });
    renderPage('SUPER_ADMIN');
    expect(await screen.findByText(/no admins have been assigned yet/i)).toBeInTheDocument();
  });

  it('surfaces the audit-log-derived admins when present', async () => {
    vi.mocked(auditApi.list).mockResolvedValueOnce({
      content: [
        {
          eventId: 'e1',
          actorId: 'superadmin-uuid',
          actorRole: 'SUPER_ADMIN',
          actionType: 'ADMIN_ASSIGNED',
          targetId: 'admin-uuid',
          reason: null,
          metadata: {},
          occurredAt: '2026-10-25T00:00:00Z',
        },
      ],
      totalElements: 1,
      totalPages: 1,
    });
    vi.mocked(adminApi.assignmentsFor).mockResolvedValueOnce([
      { id: 'a1', adminId: 'admin-uuid', scopeType: 'OFFICE', scopeValue: 'office-uuid' },
    ]);
    renderPage('SUPER_ADMIN');
    expect(await screen.findByText('admin-uuid')).toBeInTheDocument();
  });
});
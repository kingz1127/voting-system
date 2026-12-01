import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { CandidateListPage } from './CandidateListPage';
import { useAuthStore } from '../../store/authStore';

vi.mock('../../api/candidateApi', () => ({ candidateApi: { register: vi.fn(), listForOffice: vi.fn(), approve: vi.fn(), reject: vi.fn() } }));
vi.mock('../../api/electionApi', () => ({ electionApi: { listCycles: vi.fn(), listOffices: vi.fn(), getCycle: vi.fn() } }));

import { candidateApi } from '../../api/candidateApi';
import { electionApi } from '../../api/electionApi';

function setup(role: 'ADMIN' | 'SUPER_ADMIN') {
 useAuthStore.setState({
    user: { id: 'u1', role, tokenExpiresAt: Math.floor(Date.now() / 1000) + 600, sessionId: 's1' },
    isAuthenticated: true,
    requiresPasswordChange: false,
  });
  vi.mocked(electionApi.listCycles).mockResolvedValue([
    { id: 'c1', year: 2027, startDateTime: '', endDateTime: '', status: 'ACTIVE' },
  ]);
  vi.mocked(electionApi.listOffices).mockResolvedValue([
    { id: 'o1', type: 'GOVERNOR', jurisdictionLevel: 'STATE', jurisdictionValue: 'LAGOS', electionCycleId: 'c1' },
  ]);
  vi.mocked(candidateApi.listForOffice).mockResolvedValue([
    {
      id: 'cand1',
      name: 'Ada',
      partyId: 'p1',
      officeId: 'o1',
      electionCycleId: 'c1',
      jurisdictionValue: 'LAGOS',
      photoRef: null,
      manifesto: null,
      status: 'PENDING',
      registeredByAdminId: 'u1',
      approvedByAdminId: null,
      approvedAt: null,
      rejectionReason: null,
      createdAt: '',
      updatedAt: '',
    },
  ]);
}

function renderPage() {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>
        <CandidateListPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('CandidateListPage', () => {
  beforeEach(() => vi.clearAllMocks());

  it('ADMIN sees "awaiting Super Admin review", not approve/reject buttons', async () => {
    setup('ADMIN');
    renderPage();
    await screen.findByText('Ada');
    expect(screen.getByText(/awaiting super admin review/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^approve$/i })).toBeNull();
    expect(screen.queryByRole('button', { name: /^reject$/i })).toBeNull();
  });

  it('SUPER_ADMIN sees approve and reject buttons for pending candidates', async () => {
    setup('SUPER_ADMIN');
    renderPage();
    await screen.findByText('Ada');
    expect(screen.getByRole('button', { name: /^approve$/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /^reject$/i })).toBeInTheDocument();
  });
});
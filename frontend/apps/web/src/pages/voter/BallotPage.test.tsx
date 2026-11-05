import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { BallotPage } from './BallotPage';
import { useAuthStore } from '../../store/authStore';
import type { AuthenticatedUser } from '@nv/shared';

vi.mock('../../api/electionApi', () => ({
  electionApi: { listCycles: vi.fn(), getCycle: vi.fn(), listOffices: vi.fn() },
}));
vi.mock('../../api/ballotApi', () => ({
  ballotApi: { myBallot: vi.fn() },
}));

import { electionApi } from '../../api/electionApi';
import { ballotApi } from '../../api/ballotApi';

function setUser(role: AuthenticatedUser['role']) {
  useAuthStore.setState({
    user: { id: 'u1', role, tokenExpiresAt: Math.floor(Date.now() / 1000) + 600, sessionId: 's1' },
    isAuthenticated: true,
    requiresPasswordChange: false,
  });
}

function renderPage() {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={['/voter/ballot']}>
        <BallotPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('BallotPage', () => {
  beforeEach(() => {
    vi.mocked(electionApi.listCycles).mockReset();
    vi.mocked(ballotApi.myBallot).mockReset();
    useAuthStore.getState().logout();
  });

  it('denies a non-VOTER', () => {
    setUser('ADMIN');
    renderPage();
    expect(screen.getByText(/access denied/i)).toBeInTheDocument();
  });

  it('shows "no active election" when none is ACTIVE', async () => {
    setUser('VOTER');
    vi.mocked(electionApi.listCycles).mockResolvedValueOnce([
      { id: 'c1', year: 2027, startDateTime: '', endDateTime: '', status: 'SCHEDULED' },
    ]);
    renderPage();
    expect(await screen.findByText(/no active election/i)).toBeInTheDocument();
  });

  it('renders each office with an honest empty-candidates state', async () => {
    setUser('VOTER');
    vi.mocked(electionApi.listCycles).mockResolvedValueOnce([
      { id: 'c1', year: 2027, startDateTime: '2027-01-01', endDateTime: '2027-01-02', status: 'ACTIVE' },
    ]);
    vi.mocked(ballotApi.myBallot).mockResolvedValueOnce({
      electionCycleId: 'c1',
      offices: [
        {
          officeId: 'o1',
          officeType: 'GOVERNOR',
          jurisdictionValue: 'LAGOS',
          hasVoted: false,
          candidates: [],
        },
      ],
    });
    renderPage();
    expect(await screen.findByText(/governor — lagos/i)).toBeInTheDocument();
    expect(screen.getByText(/no approved candidates yet/i)).toBeInTheDocument();
  });

  it('shows "voted" badge and disables further voting per office', async () => {
    setUser('VOTER');
    vi.mocked(electionApi.listCycles).mockResolvedValueOnce([
      { id: 'c1', year: 2027, startDateTime: '', endDateTime: '', status: 'ACTIVE' },
    ]);
    vi.mocked(ballotApi.myBallot).mockResolvedValueOnce({
      electionCycleId: 'c1',
      offices: [
        {
          officeId: 'o1',
          officeType: 'GOVERNOR',
          jurisdictionValue: 'LAGOS',
          hasVoted: true,
          candidates: [{ id: 'k1', name: 'Candidate A', partyId: 'p1' }],
        },
      ],
    });
    renderPage();
    expect(await screen.findByText(/✓ voted/i)).toBeInTheDocument();
    expect(screen.getByText(/has been recorded/i)).toBeInTheDocument();
  });
});
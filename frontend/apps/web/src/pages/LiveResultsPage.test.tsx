import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { LiveResultsPage } from './LiveResultsPage';

vi.mock('../api/electionApi', () => ({
  electionApi: { listCycles: vi.fn(), listOffices: vi.fn(), getCycle: vi.fn() },
}));
vi.mock('../api/liveResultsApi', () => ({
  liveResultsApi: { snapshot: vi.fn() },
}));
vi.mock('../api/liveResultsSocket', () => ({
  connectLiveResults: vi.fn(() => ({ close: vi.fn(), status: () => 'disconnected' })),
}));

import { electionApi } from '../api/electionApi';
import { liveResultsApi } from '../api/liveResultsApi';

function renderPage() {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>
        <LiveResultsPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('LiveResultsPage', () => {
  beforeEach(() => {
    vi.mocked(electionApi.listCycles).mockReset();
    vi.mocked(electionApi.listOffices).mockReset();
    vi.mocked(liveResultsApi.snapshot).mockReset();
  });

  it('shows "no elections yet" when none exist', async () => {
    vi.mocked(electionApi.listCycles).mockResolvedValueOnce([]);
    renderPage();
    expect(await screen.findByText(/no election cycles have been created yet/i)).toBeInTheDocument();
  });

  it('shows empty tallies message when cycle has no offices', async () => {
    vi.mocked(electionApi.listCycles).mockResolvedValueOnce([
      { id: 'c1', year: 2027, startDateTime: '', endDateTime: '', status: 'ACTIVE' },
    ]);
    vi.mocked(electionApi.listOffices).mockResolvedValueOnce([]);
    renderPage();
    expect(await screen.findByText(/no votes tallied yet/i)).toBeInTheDocument();
  });

  it('renders a candidate bar when a snapshot exists', async () => {
    vi.mocked(electionApi.listCycles).mockResolvedValueOnce([
      { id: 'c1', year: 2027, startDateTime: '', endDateTime: '', status: 'ACTIVE' },
    ]);
    vi.mocked(electionApi.listOffices).mockResolvedValueOnce([
      { id: 'o1', type: 'GOVERNOR', jurisdictionLevel: 'STATE', jurisdictionValue: 'LAGOS', electionCycleId: 'c1' },
    ]);
    vi.mocked(liveResultsApi.snapshot).mockResolvedValueOnce({
      resultsVisible: true,
      updatedAt: '2026-10-25T14:32:00Z',
      entries: [
        {
          electionCycleId: 'c1',
          officeId: 'o1',
          candidateId: 'k1',
          newCount: 1234,
          currentHash: 'h',
          updatedAt: '2026-10-25T14:32:00Z',
        },
      ],
    });
    renderPage();
    expect(await screen.findByText(/1,234\s*votes/i)).toBeInTheDocument();
  });

  it('renders hidden-until-close notice when resultsVisible is false', async () => {
    vi.mocked(electionApi.listCycles).mockResolvedValueOnce([
      { id: 'c1', year: 2027, startDateTime: '', endDateTime: '', status: 'ACTIVE' },
    ]);
    vi.mocked(electionApi.listOffices).mockResolvedValueOnce([
      { id: 'o1', type: 'GOVERNOR', jurisdictionLevel: 'STATE', jurisdictionValue: 'LAGOS', electionCycleId: 'c1' },
    ]);
    vi.mocked(liveResultsApi.snapshot).mockResolvedValueOnce({
      resultsVisible: false,
      message: 'Results will be published when the election closes',
      updatedAt: '2026-10-25T14:32:00Z',
      entries: [],
    });
    renderPage();
    expect(
      await screen.findByText(/results will be published when the election closes/i),
    ).toBeInTheDocument();
  });

  it('renders the public disclaimer', async () => {
    vi.mocked(electionApi.listCycles).mockResolvedValueOnce([]);
    renderPage();
    await screen.findByText(/no election cycles/i);
    expect(screen.getByRole('note', { name: /project disclaimer/i })).toBeInTheDocument();
  });
});

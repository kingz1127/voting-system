import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { VoteConfirmPage } from './VoteConfirmPage';
import { useAuthStore } from '../../store/authStore';

vi.mock('../../api/ballotApi', () => ({
  ballotApi: { myBallot: vi.fn() },
}));
vi.mock('../../api/voteApi', () => ({
  voteApi: { castVote: vi.fn() },
}));

import { ballotApi } from '../../api/ballotApi';
import { voteApi } from '../../api/voteApi';

function setUser() {
  useAuthStore.setState({
    user: { id: 'u1', role: 'VOTER', tokenExpiresAt: Math.floor(Date.now() / 1000) + 600, sessionId: 's1' },
    isAuthenticated: true,
    requiresPasswordChange: false,
  });
}

function renderPage(url = '/voter/vote/o1?cycleId=c1&candidateId=k1') {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={[url]}>
        <Routes>
          <Route path="/voter/vote/:officeId" element={<VoteConfirmPage />} />
          <Route path="/voter/receipt" element={<div>RECEIPT</div>} />
          <Route path="/voter/ballot" element={<div>BALLOT</div>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('VoteConfirmPage', () => {
  beforeEach(() => {
    vi.mocked(ballotApi.myBallot).mockReset();
    vi.mocked(voteApi.castVote).mockReset();
    useAuthStore.getState().logout();
    setUser();
    vi.mocked(ballotApi.myBallot).mockResolvedValue({
      electionCycleId: 'c1',
      offices: [
        {
          officeId: 'o1',
          officeType: 'GOVERNOR',
          jurisdictionValue: 'LAGOS',
          hasVoted: false,
          candidates: [{ id: 'k1', name: 'Candidate A', partyId: 'p1' }],
        },
      ],
    });
  });

  it('does not auto-submit on mount', async () => {
    renderPage();
    await screen.findByText(/candidate a/i);
    expect(voteApi.castVote).not.toHaveBeenCalled();
  });

  it('requires the confirmation checkbox before submit', async () => {
    renderPage();
    await screen.findByText(/candidate a/i);
    const submit = screen.getByRole('button', { name: /submit my vote/i });
    expect(submit).toBeDisabled();
  });

  it('shows the irreversibility warning', async () => {
    renderPage();
    await screen.findByText(/candidate a/i);
    expect(screen.getByText(/this cannot be undone/i)).toBeInTheDocument();
  });

  it('navigates to receipt on success', async () => {
    vi.mocked(voteApi.castVote).mockResolvedValueOnce({
      ballotToken: 'BT-123',
      acceptedAt: '2026-10-25T14:32:00Z',
    });
    renderPage();
    await screen.findByText(/candidate a/i);
    await userEvent.click(screen.getByRole('checkbox'));
    await userEvent.click(screen.getByRole('button', { name: /submit my vote/i }));
    expect(await screen.findByText('RECEIPT')).toBeInTheDocument();
  });

  it('on network error (status 0), shows the uncertainty screen', async () => {
    vi.mocked(voteApi.castVote).mockRejectedValueOnce({
      isAxiosError: true,
      response: undefined, // no response → status 0
    });
    renderPage();
    await screen.findByText(/candidate a/i);
    await userEvent.click(screen.getByRole('checkbox'));
    await userEvent.click(screen.getByRole('button', { name: /submit my vote/i }));
    expect(
      await screen.findByText(/we couldn't confirm your vote/i),
    ).toBeInTheDocument();
    expect(screen.getByText(/do not submit again automatically/i)).toBeInTheDocument();
  });

  it('on 409 conflict, shows the backend detail and stays on the page', async () => {
    vi.mocked(voteApi.castVote).mockRejectedValueOnce({
      isAxiosError: true,
      response: {
        status: 409,
        headers: {},
        data: {
          type: 'about:blank',
          title: 'Conflict',
          status: 409,
          detail: 'You have already voted for this office.',
          instance: '/votes',
          timestamp: '',
          correlationId: 'abc',
          errors: {},
        },
      },
    });
    renderPage();
    await screen.findByText(/candidate a/i);
    await userEvent.click(screen.getByRole('checkbox'));
    await userEvent.click(screen.getByRole('button', { name: /submit my vote/i }));
    expect(
      await screen.findByText(/already voted for this office/i),
    ).toBeInTheDocument();
  });
});
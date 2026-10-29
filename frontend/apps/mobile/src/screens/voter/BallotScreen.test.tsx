import React from 'react';
import { render, screen, waitFor } from '@testing-library/react-native';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { BallotScreen } from './BallotScreen';
import { electionApi } from '../../api/electionApi';
import { ballotApi } from '../../api/ballotApi';

jest.mock('../../api/electionApi', () => ({
  electionApi: { listCycles: jest.fn() },
}));
jest.mock('../../api/ballotApi', () => ({
  ballotApi: { myBallot: jest.fn() },
}));

const navigation = { navigate: jest.fn() } as never;
const route = { key: 'Ballot', name: 'Ballot' as const, params: undefined };

function renderScreen() {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <BallotScreen navigation={navigation} route={route} />
    </QueryClientProvider>,
  );
}

describe('BallotScreen (mobile)', () => {
  beforeEach(() => jest.clearAllMocks());

  it('shows "no active election" when none is ACTIVE', async () => {
    (electionApi.listCycles as jest.Mock).mockResolvedValueOnce([]);
    renderScreen();
    expect(await screen.findByText(/no active election/i)).toBeTruthy();
  });

  it('shows honest empty-candidate message per office', async () => {
    (electionApi.listCycles as jest.Mock).mockResolvedValueOnce([
      { id: 'c1', year: 2027, startDateTime: '', endDateTime: '', status: 'ACTIVE' },
    ]);
    (ballotApi.myBallot as jest.Mock).mockResolvedValueOnce({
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
    renderScreen();
    expect(await screen.findByText(/governor — lagos/i)).toBeTruthy();
    expect(screen.getByText(/no approved candidates yet/i)).toBeTruthy();
  });

  it('shows voted badge when already voted', async () => {
    (electionApi.listCycles as jest.Mock).mockResolvedValueOnce([
      { id: 'c1', year: 2027, startDateTime: '', endDateTime: '', status: 'ACTIVE' },
    ]);
    (ballotApi.myBallot as jest.Mock).mockResolvedValueOnce({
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
    renderScreen();
    await waitFor(() => expect(screen.getByText(/✓ Voted/)).toBeTruthy());
    expect(screen.getByText(/has been recorded/i)).toBeTruthy();
  });
});
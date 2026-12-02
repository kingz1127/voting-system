import React from 'react';
import { fireEvent, render, screen } from '@testing-library/react-native';
import { BallotScreen } from './BallotScreen';
import type { useVoterHub } from '../../hooks/useVoterHub';

jest.mock('react-native-safe-area-context', () => ({
  useSafeAreaInsets: () => ({ top: 0, bottom: 0, left: 0, right: 0 }),
}));
jest.mock('../../components/Icon', () => ({
  Icon: () => null,
}));
jest.mock('../../components/FaceVerifySheet', () => ({
  FaceVerifySheet: () => null,
}));
jest.mock('../../hooks/useBallotExtras', () => ({
  useBallotExtras: () => ({ parties: {}, details: {}, partiesFailed: false, retryParties: jest.fn() }),
}));
jest.mock('../../hooks/useGeoPass', () => ({
  GeoError: class GeoError extends Error {},
  useGeoPass: () => ({
    ensurePass: jest.fn().mockResolvedValue(null),
    clearPass: jest.fn(),
    step: 'idle',
    level: null,
    consentOpen: false,
    answerConsent: jest.fn(),
  }),
}));
jest.mock('../../services/secureStorage', () => ({
  receiptStore: {
    list: jest.fn().mockResolvedValue([]),
    add: jest.fn().mockResolvedValue(undefined),
  },
}));
jest.mock('../../api/ballotVoteApi', () => ({
  ballotVoteApi: { castVote: jest.fn() },
}));

type Hub = ReturnType<typeof useVoterHub>;

function makeHub(overrides: Partial<Hub> = {}): Hub {
  return {
    profile: {
      status: 'ready',
      data: {
        id: 'p1',
        appIdentityNumber: 'AIN-1',
        voterId: 'VTR-1',
        fullName: 'Ada Obi',
        dateOfBirth: '1995-01-01',
        registeredState: 'LAGOS',
        registeredLga: 'Ikeja',
        registeredWard: 'Ward 1',
        senatorialDistrict: null,
        federalConstituency: null,
        verificationStatus: 'APPROVED',
        isDuplicateSuspect: false,
        duplicateRiskScore: null,
        suspectedOriginalId: null,
        suspectedOriginalVoterId: null,
        duplicateReason: null,
        verifiedAt: null,
        rejectionReason: null,
        createdAt: '2026-01-01T00:00:00Z',
      },
      error: null,
    },
    cycle: {
      status: 'ready',
      data: {
        id: 'c1',
        year: 2027,
        startDateTime: '2027-01-01T08:00:00Z',
        endDateTime: '2027-01-01T18:00:00Z',
        status: 'ACTIVE',
        closedAt: null,
        closedBy: null,
        closeReason: null,
        closureKind: null,
        createdAt: '2026-01-01T00:00:00Z',
        updatedAt: '2026-01-01T00:00:00Z',
      },
      error: null,
    },
    ballot: {
      status: 'ready',
      data: {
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
      },
      error: null,
    },
    turnout: { status: 'idle', data: null, error: null },
    refreshing: false,
    reload: jest.fn(),
    retry: jest.fn(),
    ...overrides,
  };
}

describe('BallotScreen (mobile)', () => {
  beforeEach(() => jest.clearAllMocks());

  it('shows pending review message when voter is not approved', async () => {
    const hub = makeHub({
      profile: {
        ...makeHub().profile,
        data: { ...makeHub().profile.data!, verificationStatus: 'PENDING_VERIFICATION' },
      },
    });
    render(<BallotScreen hub={hub} onVoteCast={jest.fn()} />);
    expect(await screen.findByText(/still under review/i)).toBeTruthy();
  });

  it('shows "no election" when cycle is null', async () => {
    const hub = makeHub({ cycle: { status: 'ready', data: null, error: null } });
    render(<BallotScreen hub={hub} onVoteCast={jest.fn()} />);
    expect(await screen.findByText(/no election has been scheduled yet/i)).toBeTruthy();
  });

  it('shows honest empty-candidate message per office', async () => {
    render(<BallotScreen hub={makeHub()} onVoteCast={jest.fn()} />);
    expect(await screen.findByText(/gubernatorial election/i)).toBeTruthy();
    expect(screen.getByText(/no approved candidates for this contest yet/i)).toBeTruthy();
  });

  it('shows voted state when already voted', async () => {
    const hub = makeHub({
      ballot: {
        status: 'ready',
        error: null,
        data: {
          electionCycleId: 'c1',
          offices: [
            {
              officeId: 'o1',
              officeType: 'GOVERNOR',
              jurisdictionValue: 'LAGOS',
              hasVoted: true,
              candidates: [{ candidateId: 'k1', name: 'Candidate A', partyId: 'p1' }],
            },
          ],
        },
      },
    });
    render(<BallotScreen hub={hub} onVoteCast={jest.fn()} />);
    expect(await screen.findByText(/vote recorded for this contest/i)).toBeTruthy();
  });

  it('updates choice bar when a candidate is selected', async () => {
    const hub = makeHub({
      ballot: {
        status: 'ready',
        error: null,
        data: {
          electionCycleId: 'c1',
          offices: [
            {
              officeId: 'o1',
              officeType: 'GOVERNOR',
              jurisdictionValue: 'LAGOS',
              hasVoted: false,
              candidates: [{ candidateId: 'k1', name: 'Candidate A', partyId: 'p1' }],
            },
          ],
        },
      },
    });
    render(<BallotScreen hub={hub} onVoteCast={jest.fn()} />);
    fireEvent.press(await screen.findByText('Candidate A'));
    expect(screen.getAllByText('Candidate A').length).toBe(2);
  });
});
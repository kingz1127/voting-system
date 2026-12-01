import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { CandidateRegistrationPage } from './CandidateRegistrationPage';
import { useAuthStore } from '../../store/authStore';

vi.mock('../../api/candidateApi', () => ({
  candidateApi: { register: vi.fn() },
}));
vi.mock('../../api/electionApi', () => ({
  electionApi: { listCycles: vi.fn(), listOffices: vi.fn() },
}));
vi.mock('../../api/partyApi', () => ({
  partyApi: { list: vi.fn() },
}));

import { candidateApi } from '../../api/candidateApi';
import { electionApi } from '../../api/electionApi';
import { partyApi } from '../../api/partyApi';

function renderPage() {
  useAuthStore.setState({
    user: { id: 'u1', role: 'ADMIN', tokenExpiresAt: Math.floor(Date.now() / 1000) + 600, sessionId: 's1' },
    isAuthenticated: true,
    requiresPasswordChange: false,
  });
  vi.mocked(electionApi.listCycles).mockResolvedValue([
    { id: 'c1', year: 2027, startDateTime: '', endDateTime: '', status: 'ACTIVE' },
  ]);
  vi.mocked(electionApi.listOffices).mockResolvedValue([
    {
      id: 'o1',
      type: 'GOVERNOR',
      jurisdictionLevel: 'STATE',
      jurisdictionValue: 'LAGOS',
      electionCycleId: 'c1',
    },
  ]);
  vi.mocked(partyApi.list).mockResolvedValue([{ id: 'p1', name: 'Party A', abbreviation: 'PA' } as any]);
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>
        <CandidateRegistrationPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('CandidateRegistrationPage', () => {
  beforeEach(() => {
    vi.mocked(candidateApi.register).mockReset();
  });

  it('shows validation errors when required fields are missing', async () => {
    renderPage();
    await screen.findByText(/party a/i);
    await userEvent.click(screen.getByRole('button', { name: /register candidate/i }));
    expect(await screen.findByText('Select an office.')).toBeInTheDocument();
    expect(screen.getByText('Select a party.')).toBeInTheDocument();
    expect(candidateApi.register).not.toHaveBeenCalled();
  });

  it('submits a valid payload with the selected office jurisdiction', async () => {
    vi.mocked(candidateApi.register).mockResolvedValueOnce({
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
    });

    renderPage();
    await screen.findByText(/party a/i);
    await userEvent.selectOptions(screen.getByLabelText(/electoral office/i), 'o1');
    await userEvent.selectOptions(screen.getByLabelText(/political party/i), 'p1');
    await userEvent.type(screen.getByLabelText(/candidate full legal name/i), 'Ada');
    await userEvent.click(screen.getByRole('button', { name: /register candidate/i }));

    await waitFor(() => expect(candidateApi.register).toHaveBeenCalledTimes(1));
    expect(candidateApi.register).toHaveBeenCalledWith(
      expect.objectContaining({
        name: 'Ada',
        partyId: 'p1',
        officeId: 'o1',
        jurisdictionValue: 'LAGOS',
        photoRef: null,
      }),
    );
  });

  it('surfaces a 403 scope error verbatim', async () => {
    vi.mocked(candidateApi.register).mockRejectedValueOnce({
      isAxiosError: true,
      response: {
        status: 403,
        headers: {},
        data: {
          type: 'about:blank',
          title: 'Forbidden',
          status: 403,
          detail: 'Admin scope does not cover LAGOS state',
          instance: '/candidates',
          timestamp: '',
          correlationId: 'x',
          errors: {},
        },
      },
    });

    renderPage();
    await screen.findByText(/party a/i);
    await userEvent.selectOptions(screen.getByLabelText(/electoral office/i), 'o1');
    await userEvent.selectOptions(screen.getByLabelText(/political party/i), 'p1');
    await userEvent.type(screen.getByLabelText(/candidate full legal name/i), 'Ada');
    await userEvent.click(screen.getByRole('button', { name: /register candidate/i }));

    expect(await screen.findByText(/admin scope does not cover lagos state/i)).toBeInTheDocument();
  });
});
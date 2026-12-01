import { describe, it, expect, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { AssignmentsPage } from './AssignmentsPage';
import { useAuthStore } from '../../store/authStore';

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
  beforeEach(() => {
    useAuthStore.getState().logout?.();
  });

  it('shows the scoped access status panel for a signed-in admin', async () => {
    renderPage();
    expect(await screen.findByText(/scoped access active/i)).toBeInTheDocument();
    expect(screen.getByText(/electoral scope authorization/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /register candidate in scope/i })).toHaveAttribute(
      'href',
      '/admin/candidates/register',
    );
    expect(screen.getByRole('link', { name: /review voters in scope/i })).toHaveAttribute(
      'href',
      '/support/pending',
    );
  });

  it('renders the project disclaimer', () => {
    renderPage();
    expect(screen.getByRole('note', { name: /project disclaimer/i })).toBeInTheDocument();
  });
});
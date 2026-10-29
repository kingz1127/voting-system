import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { VoteReceiptPage } from './VoteReceiptPage';

function renderPage(url = '/voter/receipt?token=BT-123&acceptedAt=2026-10-25T14:32:00Z') {
  return render(
    <MemoryRouter initialEntries={[url]}>
      <VoteReceiptPage />
    </MemoryRouter>,
  );
}

describe('VoteReceiptPage', () => {
  it('shows the confirmation number', () => {
    renderPage();
    expect(screen.getByText('BT-123')).toBeInTheDocument();
  });

  it('does not display any candidate or party name', () => {
    renderPage();
    // The receipt must not leak the choice.
    const body = document.body.textContent ?? '';
    expect(body).not.toMatch(/candidate/i);
    expect(body).not.toMatch(/party/i);
  });

  it('explains why the choice is not shown', () => {
    renderPage();
    expect(screen.getByText(/receipt does not show your choice/i)).toBeInTheDocument();
  });

  it('shows an empty state when no token is provided', () => {
    renderPage('/voter/receipt');
    expect(screen.getByText(/no receipt/i)).toBeInTheDocument();
  });
});
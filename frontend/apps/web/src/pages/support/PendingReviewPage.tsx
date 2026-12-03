import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { voterApi } from '../../api/voterApi';
import { normalizeApiError } from '../../api/client';
import { Disclaimer } from '../../components/Disclaimer';
import { useAuthStore } from '../../store/authStore';
import type { AuthenticatedUser, PageResponse, PendingReviewItem } from '@nv/shared';

const ALLOWED_ROLES: AuthenticatedUser['role'][] = ['ADMIN', 'SUPER_ADMIN'];

export function PendingReviewPage() {
  const role = useAuthStore((s) => s.user?.role);
  const isAllowed = role ? ALLOWED_ROLES.includes(role) : false;

  const [searchTerm, setSearchTerm] = useState('');

  const pendingQuery = useQuery({
    // Distinct key: SupportDashboardPage caches a plain array under
    // ['support', 'pending-voters']; sharing that exact key made the two pages
    // overwrite each other with different data shapes.
    queryKey: ['support', 'pending-voters', 'queue'],
    queryFn: async (): Promise<PendingReviewItem[]> => {
      // The endpoint can answer with a page object or a bare array; accept both.
      const data: unknown = await voterApi.listPendingReview(0, 20);
      return Array.isArray(data)
        ? (data as PendingReviewItem[])
        : ((data as PageResponse<PendingReviewItem> | undefined)?.content ?? []);
    },
    staleTime: 5_000,
    refetchInterval: 15_000,
    enabled: isAllowed,
  });

  if (!isAllowed) {
    return (
      <div className="p-8 text-center">
        <p className="text-danger font-bold">Access denied.</p>
        <p className="text-sm text-text-muted">
          You do not have permission to review voter applications.
        </p>
      </div>
    );
  }

  const rows = pendingQuery.data ?? [];
  const filtered = rows.filter((v) => {
    const term = searchTerm.toLowerCase();
    return (
      v.appIdentityNumber.toLowerCase().includes(term) ||
      v.registeredState.toLowerCase().includes(term)
    );
  });

  return (
    <div className="space-y-6">
      <header className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <span className="text-xs uppercase font-bold tracking-wider text-primary">
            Continuous Voter Registration (CVR)
          </span>
          <h1 className="text-3xl font-extrabold text-text dark:text-white">
            Voter Identity Verification Queue
          </h1>
          <p className="text-sm text-text-muted dark:text-gray-400">
            Inspect applicant records and prevent duplicate voting fraud before issuing credentials.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <span className="text-xs font-bold px-3 py-1.5 rounded-full bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-300">
            {rows.length} In Queue
          </span>
        </div>
      </header>

      <Disclaimer compact />

      {/* Filter Toolbar */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <input
          type="text"
          placeholder="Search by AIN or state…"
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
          className="input max-w-sm text-sm"
        />
      </div>

      {/* Applications List */}
      <div className="grid grid-cols-1 gap-4">
        {pendingQuery.isPending ? (
          <div className="p-8 text-center border border-border dark:border-surface-borderDark rounded-lg bg-surface dark:bg-surface-raisedDark">
            <p className="text-text-muted dark:text-gray-400">Loading pending verification queue from server…</p>
          </div>
        ) : pendingQuery.isError ? (
          <div role="alert" className="p-4 rounded-md bg-danger-subtle border border-danger text-danger text-sm">
            {normalizeApiError(pendingQuery.error).message}
          </div>
        ) : filtered.length === 0 ? (
          <div className="p-8 text-center border border-border dark:border-surface-borderDark rounded-lg bg-surface dark:bg-surface-raisedDark">
            <p className="text-text-muted dark:text-gray-400">
              No applications pending review.
            </p>
          </div>
        ) : (
          filtered.map((voter) => (
            <div
              key={voter.id}
              className="card dark:bg-surface-raisedDark p-5 flex flex-col md:flex-row md:items-center justify-between gap-5 border border-border dark:border-surface-borderDark"
            >
              <div className="space-y-2">
                <div className="flex items-center gap-2 flex-wrap">
                  <h3 className="text-base font-bold text-text dark:text-white font-mono">
                    {voter.appIdentityNumber}
                  </h3>
                  <span className="text-xs px-2 py-0.5 rounded bg-gray-100 dark:bg-surface-borderDark text-text-muted dark:text-gray-300">
                    {voter.registeredState}
                  </span>
                  <span className="text-[11px] font-semibold px-2 py-0.5 rounded-full bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-300">
                    {voter.verificationStatus}
                  </span>
                </div>

                <p className="text-xs text-text-muted dark:text-gray-400">
                  <strong>Submitted:</strong>{' '}
                  {new Date(voter.submittedAt).toLocaleString()}
                </p>
              </div>

              <div className="flex items-center gap-3">
                <Link
                  to={`/support/review/${voter.id}`}
                  state={{ voter }}
                  className="btn-primary px-4 py-2 text-xs font-bold whitespace-nowrap"
                >
                  Review & Decide →
                </Link>
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
}
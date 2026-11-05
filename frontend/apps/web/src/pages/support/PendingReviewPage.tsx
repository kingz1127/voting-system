import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { voterAdminApi } from '../../api/voterAdminApi';
import { normalizeApiError } from '../../api/client';
import { Disclaimer } from '../../components/Disclaimer';
import { Button } from '../../components/Button';

export function PendingReviewPage() {
  const [searchTerm, setSearchTerm] = useState('');
  const [filterDuplicatesOnly, setFilterDuplicatesOnly] = useState(false);

  const pendingQuery = useQuery({
    queryKey: ['support', 'pending-voters'],
    queryFn: () => voterAdminApi.listPendingVoters(),
    staleTime: 5_000,
    refetchInterval: 15_000,
  });

  const voters = pendingQuery.data ?? [];
  const filtered = voters.filter((v) => {
    const matchesSearch =
      v.fullName.toLowerCase().includes(searchTerm.toLowerCase()) ||
      v.appIdentityNumber.toLowerCase().includes(searchTerm.toLowerCase()) ||
      v.registeredState.toLowerCase().includes(searchTerm.toLowerCase());
    return filterDuplicatesOnly ? matchesSearch && v.isDuplicateSuspect : matchesSearch;
  });

  const duplicateCount = voters.filter((v) => v.isDuplicateSuspect).length;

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
          {duplicateCount > 0 && (
            <span className="text-xs font-bold px-3 py-1.5 rounded-full bg-red-100 text-red-800 dark:bg-red-950 dark:text-red-300 animate-pulse">
              ⚠️ {duplicateCount} Duplicate Flag{duplicateCount === 1 ? '' : 's'}
            </span>
          )}
          <span className="text-xs font-bold px-3 py-1.5 rounded-full bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-300">
            {voters.length} In Queue
          </span>
        </div>
      </header>

      <Disclaimer compact />

      {/* Filter Toolbar */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <input
          type="text"
          placeholder="Search by name, AIN, or state…"
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
          className="input max-w-sm text-sm"
        />

        <label className="flex items-center gap-2 text-xs font-semibold cursor-pointer text-text dark:text-gray-200">
          <input
            type="checkbox"
            checked={filterDuplicatesOnly}
            onChange={(e) => setFilterDuplicatesOnly(e.target.checked)}
            className="w-4 h-4 text-primary rounded"
          />
          Show Duplicate Suspects Only ({duplicateCount})
        </label>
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
              {filterDuplicatesOnly
                ? 'No suspected duplicates found in the queue.'
                : 'No pending voter applications in the review queue.'}
            </p>
          </div>
        ) : (
          filtered.map((voter) => (
            <div
              key={voter.id}
              className={`card dark:bg-surface-raisedDark p-5 flex flex-col md:flex-row md:items-center justify-between gap-5 transition-all ${
                voter.isDuplicateSuspect
                  ? 'border-2 border-red-500 bg-red-50/20 dark:bg-red-950/20'
                  : 'border border-border dark:border-surface-borderDark'
              }`}
            >
              <div className="space-y-2">
                <div className="flex items-center gap-2 flex-wrap">
                  <h3 className="text-base font-bold text-text dark:text-white">{voter.fullName}</h3>
                  <span className="font-mono text-xs px-2 py-0.5 rounded bg-gray-100 dark:bg-surface-borderDark text-text-muted dark:text-gray-300">
                    {voter.appIdentityNumber}
                  </span>

                  {voter.isDuplicateSuspect ? (
                    <span className="text-[11px] font-extrabold px-2 py-0.5 rounded-full bg-red-600 text-white">
                      ⚠️ FRAUD ALERT: {Math.round((voter.duplicateRiskScore ?? 0.8) * 100)}% Match
                    </span>
                  ) : (
                    <span className="text-[11px] font-semibold px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300">
                      ✓ Clean Record
                    </span>
                  )}
                </div>

                <div className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-text-muted dark:text-gray-400">
                  <span><strong>Jurisdiction:</strong> {voter.registeredState} / {voter.registeredLga}</span>
                  <span><strong>Ward:</strong> {voter.registeredWard}</span>
                  <span><strong>Submitted:</strong> {new Date(voter.createdAt).toLocaleString()}</span>
                </div>

                {voter.isDuplicateSuspect && (
                  <div className="p-2 rounded bg-red-100 dark:bg-red-950/60 text-red-900 dark:text-red-200 text-xs font-medium">
                    {voter.duplicateReason}
                  </div>
                )}
              </div>

              <div className="flex items-center gap-3">
                <Link to={`/support/review/${voter.id}`} state={{ voter }}>
                  <Button
                    variant={voter.isDuplicateSuspect ? 'danger' : 'primary'}
                    className="px-4 py-2 text-xs font-bold whitespace-nowrap"
                  >
                    {voter.isDuplicateSuspect ? 'Inspect Fraud Warning →' : 'Review & Decide →'}
                  </Button>
                </Link>
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
}
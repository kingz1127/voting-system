import { Link } from 'react-router-dom';
import { useEffect, useMemo, useRef, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type {
  LiveConnectionStatus,
  LiveResultsMessage,
  Office,
} from '@nv/shared';
import { electionApi } from '../api/electionApi';
import { liveResultsApi } from '../api/liveResultsApi';
import { connectLiveResults, type LiveResultsHandle } from '../api/liveResultsSocket';
import { normalizeApiError } from '../api/client';
import { Disclaimer } from '../components/Disclaimer';
import { Button } from '../components/Button';
import { config } from '../constants/config';

export function LiveResultsPage() {
  const reduce = useReducedMotion();
  const [selectedCycleId, setSelectedCycleId] = useState<string | null>(null);
  const [selectedOfficeId, setSelectedOfficeId] = useState<string | null>(null);
  const [messages, setMessages] = useState<LiveResultsMessage[]>([]);
  const [wsVisibility, setWsVisibility] = useState<{
    resultsVisible: boolean;
    message?: string;
  } | null>(null);
  const [connStatus, setConnStatus] = useState<LiveConnectionStatus>('connecting');
  const socketRef = useRef<LiveResultsHandle | null>(null);

  const cyclesQuery = useQuery({
    queryKey: ['live-results', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 30_000,
  });

  const effectiveCycleId = useMemo(() => {
    if (selectedCycleId) return selectedCycleId;
    if (!cyclesQuery.data?.length) return null;
    const active = cyclesQuery.data.find((c) => c.status === 'ACTIVE');
    const closed = cyclesQuery.data.find((c) => c.status === 'CLOSED');
    return (active ?? closed ?? cyclesQuery.data[0])?.id ?? null;
  }, [selectedCycleId, cyclesQuery.data]);

  const officesQuery = useQuery({
    queryKey: ['live-results', 'offices', effectiveCycleId],
    queryFn: () => electionApi.listOffices({ electionCycleId: effectiveCycleId! }),
    enabled: !!effectiveCycleId,
    staleTime: 30_000,
  });

  const effectiveOfficeId = useMemo(() => {
    if (selectedOfficeId) return selectedOfficeId;
    return officesQuery.data?.[0]?.id ?? null;
  }, [selectedOfficeId, officesQuery.data]);

  const snapshotQuery = useQuery({
    queryKey: ['live-results', 'snapshot', effectiveCycleId, effectiveOfficeId],
    queryFn: () => liveResultsApi.snapshot(effectiveCycleId!, effectiveOfficeId!),
    enabled: !!effectiveCycleId && !!effectiveOfficeId,
    staleTime: 5_000,
  });

  const selectedCycle = cyclesQuery.data?.find((c) => c.id === effectiveCycleId);
  const isForceClosed =
    (selectedCycle?.status as string) === 'FORCE_CLOSED' ||
    (selectedCycle?.status === 'CLOSED' &&
      selectedCycle.endDateTime &&
      new Date(selectedCycle.endDateTime) > new Date());
  const isNaturallyEnded = selectedCycle?.status === 'CLOSED' && !isForceClosed;

  useEffect(() => {
    setMessages([]);
    setWsVisibility(null);
  }, [effectiveCycleId, effectiveOfficeId]);

  useEffect(() => {
    if (!effectiveCycleId || !effectiveOfficeId || isForceClosed) return;
    socketRef.current?.close();
    const handle = connectLiveResults(
      effectiveCycleId,
      effectiveOfficeId,
      (update) => {
        setWsVisibility({
          resultsVisible: update.resultsVisible,
          message: update.message,
        });

        if (!update.resultsVisible) {
          setMessages([]);
          return;
        }

        setMessages((prev) => {
          const byCandidate = new Map(prev.map((m) => [m.candidateId, m]));
          for (const entry of update.entries) {
            byCandidate.set(entry.candidateId, entry);
          }
          return Array.from(byCandidate.values());
        });
      },
      setConnStatus,
    );
    socketRef.current = handle;
    return () => handle.close();
  }, [effectiveCycleId, effectiveOfficeId, isForceClosed]);

  if (cyclesQuery.isPending) {
    return (
      <div className="max-w-4xl mx-auto p-6 space-y-4">
        <div className="h-8 w-48 bg-gray-200 dark:bg-gray-700 rounded animate-pulse" />
        <div className="h-48 bg-gray-100 dark:bg-gray-800 rounded animate-pulse" />
      </div>
    );
  }

  if (cyclesQuery.isError) {
    return (
      <div className="max-w-4xl mx-auto p-6 space-y-4">
        <div role="alert" className="p-4 rounded-md bg-danger-subtle text-danger border border-danger">
          {normalizeApiError(cyclesQuery.error).message}
        </div>
        <Button onClick={() => cyclesQuery.refetch()}>Retry</Button>
      </div>
    );
  }

  if (!effectiveCycleId || !selectedCycle) {
    return (
      <div className="max-w-4xl mx-auto p-6 space-y-4 text-center">
        <h1 className="text-2xl font-bold">No Elections Active</h1>
        <p className="text-text-muted">No election cycles have been created yet.</p>
        <Disclaimer compact />
      </div>
    );
  }

  // Snapshot query errored (e.g. 500, network down): show a retryable error banner
  if (snapshotQuery.isError) {
    return (
      <div className="max-w-4xl mx-auto p-6 space-y-4">
        <div role="alert" className="p-4 rounded-md bg-danger-subtle text-danger border border-danger">
          {normalizeApiError(snapshotQuery.error).message}
        </div>
        <Button onClick={() => snapshotQuery.refetch()}>Retry</Button>
        <Disclaimer compact />
      </div>
    );
  }

  const office = officesQuery.data?.find((o) => o.id === effectiveOfficeId);
  const snapshot = snapshotQuery.data;

  const resultsVisible = wsVisibility
    ? wsVisibility.resultsVisible
    : (snapshot?.resultsVisible ?? true);

  const hiddenMessage = !resultsVisible
    ? (wsVisibility?.message ??
        snapshot?.message ??
        'Results will be published when the election closes.')
    : null;

  // If force-closed or results are hidden until close: purge displayed tallies
  const rawChartData =
    isForceClosed || !resultsVisible
      ? []
      : messages.length > 0
      ? messages
      : snapshot?.entries ?? [];

  // Sort descending: highest votes at the top
  const sortedChartData = [...rawChartData].sort((a, b) => b.newCount - a.newCount);
  const totalVotesCount = sortedChartData.reduce((acc, curr) => acc + curr.newCount, 0);

  const lastUpdated =
    sortedChartData.reduce<string | null>(
      (latest, m) => (!latest || m.updatedAt > latest ? m.updatedAt : latest),
      null,
    ) ??
    snapshot?.updatedAt ??
    null;

  return (
    <motion.main
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className="max-w-4xl mx-auto p-4 sm:p-6 space-y-6"
    >
      <header className="space-y-1">
        <div className="flex items-center gap-2">
          <span className="text-xs uppercase font-bold tracking-wider text-primary">
            Public Live Results Ledger
          </span>
          <span
            className={`text-xs px-2 py-0.5 rounded-full font-bold ${
              isForceClosed
                ? 'bg-red-100 text-red-800 dark:bg-red-950 dark:text-red-300'
                : isNaturallyEnded
                ? 'bg-gray-200 text-gray-800 dark:bg-gray-800 dark:text-gray-300'
                : 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300'
            }`}
          >
            {isForceClosed ? 'FORCE CLOSED / TERMINATED' : isNaturallyEnded ? 'CONCLUDED' : 'LIVE'}
          </span>
        </div>

        <h1 className="text-3xl font-extrabold text-text dark:text-white">
          {selectedCycle.year} Election Results
        </h1>
        <p className="text-sm text-text-muted dark:text-gray-400">
          {office ? `${officeTitle(office)} — ${office.jurisdictionValue}` : 'Select a race below'}
        </p>
      </header>

      <Disclaimer compact />

      {/* Cycle & Office Selectors */}
      <div className="flex flex-wrap gap-3">
        <div>
          <label className="block text-xs font-semibold text-text-muted mb-1">Election Cycle</label>
          <select
            value={effectiveCycleId}
            onChange={(e) => {
              setSelectedCycleId(e.target.value);
              setSelectedOfficeId(null);
            }}
            className="input text-sm"
          >
            {cyclesQuery.data?.map((c) => (
              <option key={c.id} value={c.id}>
                {c.year} ({c.status})
              </option>
            ))}
          </select>
        </div>

        {officesQuery.data && officesQuery.data.length > 0 && (
          <div>
            <label className="block text-xs font-semibold text-text-muted mb-1">Electoral Office</label>
            <select
              value={effectiveOfficeId ?? ''}
              onChange={(e) => setSelectedOfficeId(e.target.value)}
              className="input text-sm"
            >
              {officesQuery.data.map((o) => (
                <option key={o.id} value={o.id}>
                  {officeTitle(o)} — {o.jurisdictionValue}
                </option>
              ))}
            </select>
          </div>
        )}
      </div>

      {/* Force-Closed Banner: Purges candidate data and announces termination */}
      {isForceClosed && (
        <div
          role="alert"
          className="p-5 rounded-lg border-2 border-danger bg-danger-subtle dark:bg-red-950/40 text-danger space-y-2"
        >
          <div className="flex items-center gap-2">
            <span className="text-2xl">⚠️</span>
            <strong className="text-lg">ELECTION TERMINATED: FORCE-CLOSED BY SUPER ADMINISTRATOR</strong>
          </div>
          <p className="text-sm leading-relaxed text-gray-800 dark:text-red-200">
            This election cycle was terminated prior to its constitutional conclusion. Pursuant to electoral integrity protocols,
            <strong> all candidates, in-flight ballots, and preliminary tallies for this cycle have been voided and purged from display.</strong>
          </p>
          <p className="text-xs text-text-muted dark:text-gray-400 pt-1 border-t border-red-200 dark:border-red-900">
            Audit logs retain the administrative justification and cryptographic cancellation block for judicial inquiry.
          </p>
        </div>
      )}

      {/* Naturally Ended Banner */}
      {isNaturallyEnded && !isForceClosed && (
        <div className="p-4 rounded-lg border border-border dark:border-surface-borderDark bg-surface dark:bg-surface-raisedDark flex items-center justify-between">
          <div>
            <strong className="text-text dark:text-white text-sm">Official Election Results Concluded</strong>
            <p className="text-xs text-text-muted dark:text-gray-400">
              Voting period has expired. Final verified aggregates displayed below.
            </p>
          </div>
          <span className="text-xs font-bold px-2 py-1 rounded bg-gray-200 dark:bg-gray-700">Final Tally</span>
        </div>
      )}

      {!isForceClosed && <ConnectionStatusBanner status={connStatus} lastUpdated={lastUpdated} />}

      {/* Leaderboard Results (Sorted from top winner to lowest) */}
      {!isForceClosed && (
        <div className="space-y-4">
          {sortedChartData.length === 0 ? (
            <div className="p-8 border border-border dark:border-surface-borderDark rounded-lg text-center text-text-muted dark:text-gray-400 bg-surface dark:bg-surface-raisedDark">
              {hiddenMessage ?? 'No votes tallied yet for this race. Results stream here in real time.'}
            </div>
          ) : (
            <div className="space-y-3">
              {sortedChartData.map((candidate, idx) => {
                const isLeading = idx === 0 && candidate.newCount > 0;
                const max = Math.max(...sortedChartData.map((x) => x.newCount), 1);
                const pct = totalVotesCount > 0 ? (candidate.newCount / totalVotesCount) * 100 : 0;
                const barWidthPct = (candidate.newCount / max) * 100;

                return (
                  <div
                    key={candidate.candidateId}
                    className={`card dark:bg-surface-raisedDark dark:border-surface-borderDark p-4 space-y-2 relative overflow-hidden ${
                      isLeading ? 'border-2 border-primary shadow-md' : ''
                    }`}
                  >
                    <div className="flex justify-between items-center">
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-sm font-bold text-text dark:text-white">
                          #{idx + 1}
                        </span>
                        <div>
                          <span className="text-sm font-bold text-text dark:text-white">
                            Candidate ID: {candidate.candidateId.slice(0, 10)}…
                          </span>
                          {isLeading && (
                            <span className="ml-2 inline-flex items-center gap-1 text-[10px] font-extrabold uppercase px-2 py-0.5 rounded-full bg-emerald-500 text-white shadow-xs">
                              ★ {isNaturallyEnded ? 'WINNER / ELECTED' : 'CURRENT LEADER'}
                            </span>
                          )}
                        </div>
                      </div>

                      <div className="text-right">
                        <span className="text-base font-extrabold text-text dark:text-white">
                          {candidate.newCount.toLocaleString()} votes
                        </span>
                        <span className="text-xs text-text-muted dark:text-gray-400 ml-2">
                          ({pct.toFixed(1)}%)
                        </span>
                      </div>
                    </div>

                    {/* Progress Bar */}
                    <div className="h-3 w-full bg-gray-100 dark:bg-gray-800 rounded-full overflow-hidden">
                      <motion.div
                        initial={{ width: 0 }}
                        animate={{ width: `${barWidthPct}%` }}
                        transition={{ duration: reduce ? 0 : 0.4 }}
                        className={`h-full rounded-full ${
                          isLeading ? 'bg-primary' : 'bg-gray-400 dark:bg-gray-600'
                        }`}
                      />
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      <footer className="pt-4 border-t border-border dark:border-surface-borderDark flex justify-between items-center text-xs text-text-muted dark:text-gray-400">
        <Link to="/tally" className="text-primary hover:underline font-semibold">
          Audit SHA-256 Hash Chain →
        </Link>
        <span>Technical Support: {config.supportEmail}</span>
      </footer>
    </motion.main>
  );
}

function ConnectionStatusBanner({
  status,
  lastUpdated,
}: {
  status: LiveConnectionStatus;
  lastUpdated: string | null;
}) {
  return (
    <div className="p-2.5 rounded-md text-xs flex justify-between items-center bg-surface dark:bg-surface-raisedDark border border-border dark:border-surface-borderDark">
      <div className="flex items-center gap-2">
        <span
          className={`w-2.5 h-2.5 rounded-full ${
            status === 'connected'
              ? 'bg-emerald-500 animate-pulse'
              : status === 'reconnecting'
              ? 'bg-amber-500'
              : 'bg-red-500'
          }`}
        />
        <span className="font-medium text-text dark:text-gray-300">
          {status === 'connected'
            ? 'Live WebSocket Feed Active'
            : status === 'reconnecting'
            ? 'Reconnecting Stream…'
            : 'Snapshot Polling Mode'}
        </span>
      </div>

      {lastUpdated && (
        <span className="text-text-muted dark:text-gray-400">
          Last tally received: {new Date(lastUpdated).toLocaleTimeString()}
        </span>
      )}
    </div>
  );
}

function officeTitle(o: Office): string {
  switch (o.type) {
    case 'PRESIDENT': return 'President of the Federation';
    case 'GOVERNOR': return 'Executive Governor';
    case 'SENATOR': return 'Senator of the Federal Republic';
    case 'HOUSE_OF_REPS': return 'Member, House of Representatives';
    case 'CHAIRMAN': return 'LGA Executive Chairman';
    case 'COUNCILLOR': return 'Ward Councillor';
    default: return o.type;
  }
}
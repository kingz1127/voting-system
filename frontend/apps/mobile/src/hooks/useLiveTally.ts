import { useCallback, useEffect, useRef, useState } from 'react';
import { connectLiveResults } from '../api/liveResultsSocket';
import { normalizeApiError } from '../api/client';
import { liveApi } from '../api/liveApi';
import { useAppActive } from './useAppActive';

export type LiveMode = 'live' | 'polling' | 'final' | 'paused' | 'offline';

interface Options {
  electionCycleId: string | null;
  officeId: string | null;
  /** The screen is visible and the election exists. */
  enabled: boolean;
  /** ACTIVE: poll + socket. SCHEDULED: slow poll. CLOSED: fetch once. */
  phase: 'ACTIVE' | 'SCHEDULED' | 'CLOSED' | null;
}

const POLL_ACTIVE_MS = 5_000;
const POLL_SCHEDULED_MS = 30_000;
/** Give up on the socket if it has not connected by then (service may not exist). */
const SOCKET_GIVE_UP_MS = 12_000;

/**
 * Tally for one office. REST polling is the source of truth (always works with
 * the tally service). If your STOMP live-results service is reachable, its
 * messages bump counts instantly in between polls; counts only ever go up.
 */
export function useLiveTally({ electionCycleId, officeId, enabled, phase }: Options) {
  const appActive = useAppActive();
  const [counts, setCounts] = useState<Record<string, number>>({});
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>('loading');
  const [error, setError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);
  const [socketUp, setSocketUp] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const run = useRef(0);

  const fetchNow = useCallback(async () => {
    if (!electionCycleId || !officeId) return;
    const id = run.current;
    try {
      const t = await liveApi.tally(officeId, electionCycleId);
      if (id !== run.current) return;
      setCounts(Object.fromEntries(t.candidates.map((c) => [c.candidateId, c.count])));
      setLastUpdated(new Date());
      setStatus('ready');
      setError(null);
    } catch (e) {
      if (id !== run.current) return;
      setError(normalizeApiError(e).message);
      setStatus((s) => (s === 'ready' ? 'ready' : 'error')); // keep showing the last good data
    }
  }, [electionCycleId, officeId]);

  // reset when the office changes
  useEffect(() => {
    run.current += 1;
    setCounts({});
    setStatus('loading');
    setError(null);
    setLastUpdated(null);
    setSocketUp(false);
  }, [electionCycleId, officeId]);

  // polling loop
  useEffect(() => {
    if (!enabled || !electionCycleId || !officeId || !phase || !appActive) return;
    let stop = false;
    let timer: ReturnType<typeof setTimeout> | null = null;
    const interval = phase === 'ACTIVE' ? POLL_ACTIVE_MS : phase === 'SCHEDULED' ? POLL_SCHEDULED_MS : null;
    const tick = async () => {
      await fetchNow();
      if (!stop && interval) timer = setTimeout(tick, interval);
    };
    tick();
    return () => {
      stop = true;
      if (timer) clearTimeout(timer);
    };
  }, [enabled, electionCycleId, officeId, phase, appActive, fetchNow]);

  // optional live socket (only while voting is open)
  useEffect(() => {
    if (!enabled || !electionCycleId || !officeId || phase !== 'ACTIVE' || !appActive) return;
    let handle: { close: () => void } | null = null;
    let giveUp: ReturnType<typeof setTimeout> | null = null;
    const id = run.current;
    try {
      handle = connectLiveResults(
        electionCycleId,
        officeId,
        (update) => {
          if (id !== run.current || !update.resultsVisible) return;
          setCounts((c) => {
            const next = { ...c };
            for (const entry of update.entries) {
              if (entry.newCount > (next[entry.candidateId] ?? -1)) {
                next[entry.candidateId] = entry.newCount;
              }
            }
            return next;
          });
          setLastUpdated(new Date());
        },
        (s) => {
          if (id !== run.current) return;
          setSocketUp(s === 'connected');
          if (s === 'connected' && giveUp) {
            clearTimeout(giveUp);
            giveUp = null;
          }
        },
      );
      giveUp = setTimeout(() => {
        handle?.close();
        handle = null;
        setSocketUp(false);
      }, SOCKET_GIVE_UP_MS);
    } catch {
      setSocketUp(false);
    }
    return () => {
      if (giveUp) clearTimeout(giveUp);
      handle?.close();
      setSocketUp(false);
    };
  }, [enabled, electionCycleId, officeId, phase, appActive]);

  const refresh = useCallback(async () => {
    setRefreshing(true);
    await fetchNow();
    setRefreshing(false);
  }, [fetchNow]);

  let mode: LiveMode = 'polling';
  if (phase === 'CLOSED') mode = 'final';
  else if (phase === 'SCHEDULED') mode = 'paused';
  else if (status === 'error' || (error && status === 'ready' && !socketUp)) mode = 'offline';
  else if (socketUp) mode = 'live';

  return { counts, status, error, lastUpdated, mode, refreshing, refresh, retry: fetchNow };
}

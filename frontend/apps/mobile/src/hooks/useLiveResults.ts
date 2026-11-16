import { useCallback, useEffect, useRef, useState } from 'react';
import { normalizeApiError } from '../api/client';
import { liveApi } from '../api/liveApi';
import { connectLiveSocket } from '../api/liveSocket';
import type { ElectionCycleResponse } from '../api/types.hub';
import type { LiveMessage } from '../api/types.live';
import { resultsAvailableUntil } from '../utils/retention';
import { useAppActive } from './useAppActive';

export type ResultsState =
  /** Voting has not closed yet: counts are intentionally hidden (server policy). */
  | { kind: 'hidden' }
  /** Force-closed by a Super Admin: everything was wiped. */
  | { kind: 'withdrawn'; reason: string | null }
  /** Closed by itself, but the 7-day public window is over. */
  | { kind: 'expired'; endedAt: Date }
  | { kind: 'loading' }
  /** Closed, final counts are still being published. */
  | { kind: 'finalising' }
  | { kind: 'unavailable' }
  | { kind: 'ready'; counts: Record<string, number>; updatedAt: Date | null }
  | { kind: 'error'; message: string };

const FINALISING_POLL_MS = 5_000;
const SOCKET_GIVE_UP_MS = 12_000;

/**
 * What the cycle alone already tells us, so no request is needed:
 *  - not closed yet            -> hidden (the server hides counts until close)
 *  - force-closed              -> withdrawn
 *  - closed by itself, > 7 days -> expired
 *  - closed by itself, inside the window -> null (ask the server)
 */
export function deriveStaticState(cycle: ElectionCycleResponse | null, now: number = Date.now()): ResultsState | null {
  if (!cycle) return null;
  if (cycle.status !== 'CLOSED') return { kind: 'hidden' };
  if (cycle.closureKind === 'FORCED') return { kind: 'withdrawn', reason: cycle.closeReason };
  const until = resultsAvailableUntil(cycle);
  if (now > until.getTime()) return { kind: 'expired', endedAt: until };
  return null;
}

/** live-results payload -> screen state (pure). */
function toState(msg: LiveMessage): ResultsState {
  if (msg.wiped) return { kind: 'withdrawn', reason: msg.reason ?? null };
  if (msg.resultsVisible && msg.candidates) {
    return {
      kind: 'ready',
      counts: Object.fromEntries(msg.candidates.map((c) => [c.candidateId, c.count])),
      updatedAt: msg.updatedAt ? new Date(msg.updatedAt) : new Date(),
    };
  }
  return { kind: 'finalising' };
}

/**
 * Results for one race, following the live-results server's rules:
 *  - before the election closes: nothing to show (hidden);
 *  - force-closed: withdrawn (the server answers 410 and pushes "wiped");
 *  - closed by itself: final counts for 7 days, then gone.
 * No network calls are made for the first three cases.
 */
export function useLiveResults(cycle: ElectionCycleResponse | null, officeId: string | null, enabled: boolean) {
  const appActive = useAppActive();
  const [state, setState] = useState<ResultsState>({ kind: 'loading' });
  const [socketUp, setSocketUp] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const run = useRef(0);

  const staticState = deriveStaticState(cycle);

  const apply = useCallback((msg: LiveMessage, id: number) => {
    if (id !== run.current) return;
    setState(toState(msg));
  }, []);

  /** Returns the state it set (or null if superseded), so callers can decide whether to poll again. */
  const fetchSnapshot = useCallback(async (): Promise<ResultsState['kind'] | null> => {
    if (!cycle || !officeId) return null;
    const id = run.current;
    try {
      const r = await liveApi.snapshot(cycle.id, officeId);
      if (id !== run.current) return null;
      const next: ResultsState =
        r.kind === 'ok'
          ? toState(r.data)
          : r.kind === 'wiped'
            ? { kind: 'withdrawn', reason: r.data.reason ?? null }
            : { kind: 'unavailable' };
      setState(next);
      return next.kind;
    } catch (e) {
      if (id !== run.current) return null;
      setState((s) => (s.kind === 'ready' ? s : { kind: 'error', message: normalizeApiError(e).message }));
      return 'error';
    }
  }, [cycle, officeId]);

  // reset on a different race / cycle
  useEffect(() => {
    run.current += 1;
    setSocketUp(false);
    setState(staticState ?? { kind: 'loading' });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [cycle?.id, cycle?.status, cycle?.closureKind, officeId]);

  const live = enabled && !!cycle && !!officeId && staticState === null && appActive;

  // one fetch when the race is shown; keep polling only while counts are being finalised
  useEffect(() => {
    if (!live) return;
    let stop = false;
    let timer: ReturnType<typeof setTimeout> | null = null;
    const tick = async () => {
      const kind = await fetchSnapshot();
      if (!stop && kind === 'finalising') timer = setTimeout(tick, FINALISING_POLL_MS);
    };
    tick();
    return () => {
      stop = true;
      if (timer) clearTimeout(timer);
    };
  }, [live, fetchSnapshot]);

  // live socket: pushes the full counts, and "wiped" if the election is force-closed
  useEffect(() => {
    if (!live || !cycle || !officeId) return;
    const id = run.current;
    let giveUp: ReturnType<typeof setTimeout> | null = null;
    const handle = connectLiveSocket(
      cycle.id,
      officeId,
      (msg) => {
        if (msg.officeId && msg.officeId !== officeId) return;
        apply(msg, id);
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
    giveUp = setTimeout(() => handle.close(), SOCKET_GIVE_UP_MS);
    return () => {
      if (giveUp) clearTimeout(giveUp);
      handle.close();
      setSocketUp(false);
    };
  }, [live, cycle, officeId, apply]);

  const refresh = useCallback(async () => {
    if (!live) return;
    setRefreshing(true);
    await fetchSnapshot();
    setRefreshing(false);
  }, [live, fetchSnapshot]);

  return { state, socketUp, refreshing, refresh };
}

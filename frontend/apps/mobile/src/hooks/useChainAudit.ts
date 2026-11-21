import { useCallback, useEffect, useRef, useState } from 'react';
import { auditApi, type ChainPage } from '../api/auditApi';
import { normalizeApiError } from '../api/client';
import { liveApi } from '../api/liveApi';
import type { ElectionCycleResponse } from '../api/types.hub';
import { ChainVerifier, diffCounts, type Failure } from '../utils/chainVerify';

export const QUICK_WINDOW = 500;
export const FULL_PAGE = 2000;
/** About 300 bytes per entry on the wire (measured on a generated chain). */
export const BYTES_PER_ENTRY = 310;

export interface PublishedHead {
  /** chainHash broadcast by live-results (an independent channel from the audit endpoint). null = not available. */
  chainHash: string | null;
  counts: Record<string, number> | null;
}

export interface QuickCheck {
  ok: boolean;
  failure: Failure | null;
  verified: number;
  /** the last entry reached is the real head (server-reported) */
  endsAtHead: boolean;
  /** head equals the chainHash published with the results; null = could not compare */
  matchesPublished: boolean | null;
  /** the window started at entry 1, so it also proves the start of the chain */
  fromStart: boolean;
}

export interface FullCheck {
  ok: boolean;
  failure: Failure | null;
  verified: number;
  endsAtHead: boolean;
  /** recomputed counts equal the published results; null = nothing to compare with */
  countsMatch: boolean | null;
  differing: { candidateId: string; chain: number; published: number }[];
  counts: Record<string, number>;
}

export type AuditState =
  | { kind: 'idle' }
  | { kind: 'loading' }
  | { kind: 'notClosed' }
  | { kind: 'withdrawn' }
  | { kind: 'empty' }
  | { kind: 'error'; message: string }
  | { kind: 'ready'; total: number; headSequence: number; headHash: string; quick: QuickCheck };

async function publishedHead(cycleId: string, officeId: string): Promise<PublishedHead> {
  try {
    const r = await liveApi.snapshot(cycleId, officeId);
    if (r.kind !== 'ok' || !r.data.resultsVisible) return { chainHash: null, counts: null };
    return {
      chainHash: r.data.chainHash ?? null,
      counts: r.data.candidates ? Object.fromEntries(r.data.candidates.map((c) => [c.candidateId, c.count])) : null,
    };
  } catch {
    return { chainHash: null, counts: null };
  }
}

const tick = () => new Promise<void>((r) => setTimeout(r, 0));

/**
 * Independent verification of one office's tally. Everything is recomputed on the phone; the server is not trusted.
 *  - quick(): the last 500 entries + the head, cross-checked against the hash published with the results.
 *  - full():  every entry from the start, streamed page by page, then the final counts vs the published results.
 */
export function useChainAudit(cycle: ElectionCycleResponse | null, officeId: string | null, enabled: boolean) {
  const [state, setState] = useState<AuditState>({ kind: 'idle' });
  const [full, setFull] = useState<FullCheck | null>(null);
  const [progress, setProgress] = useState<{ done: number; total: number } | null>(null);
  const [fullError, setFullError] = useState<string | null>(null);
  const run = useRef(0);
  const cancelled = useRef(false);
  const published = useRef<PublishedHead>({ chainHash: null, counts: null });

  const closed = cycle?.status === 'CLOSED';
  const forced = closed && cycle?.closureKind === 'FORCED';

  const runQuick = useCallback(async () => {
    if (!cycle || !officeId) return;
    const id = ++run.current;
    cancelled.current = true; // stop any full run for the previous office
    setFull(null);
    setProgress(null);
    setFullError(null);
    if (forced) {
      setState({ kind: 'withdrawn' });
      return;
    }
    if (!closed) {
      setState({ kind: 'notClosed' });
      return;
    }
    setState({ kind: 'loading' });
    try {
      // 1) cheap: one entry, just to learn the size and the head
      const meta = await auditApi.chain(officeId, cycle.id, 0, 1);
      if (id !== run.current) return;
      if (meta.kind === 'withdrawn') return setState({ kind: 'withdrawn' });
      if (meta.kind === 'notClosed') return setState({ kind: 'notClosed' });
      const { totalEntries, headSequence, headHash } = meta.page;
      if (totalEntries === 0) return setState({ kind: 'empty' });

      // 2) the tail of the chain, verified here
      const after = Math.max(0, headSequence - QUICK_WINDOW);
      const tail = await auditApi.chain(officeId, cycle.id, after, QUICK_WINDOW);
      if (id !== run.current) return;
      if (tail.kind !== 'ok') return setState({ kind: tail.kind === 'withdrawn' ? 'withdrawn' : 'notClosed' });
      const fromStart = after === 0;
      const v = new ChainVerifier(cycle.id, officeId, fromStart ? undefined : { nextSequence: after + 1, expectedPrevious: null });
      const failure = v.feed(tail.page.entries);
      const endsAtHead = v.endsAt(headSequence, headHash);

      // 3) the same head, learned from a different service (live-results)
      published.current = await publishedHead(cycle.id, officeId);
      if (id !== run.current) return;
      const matchesPublished = published.current.chainHash === null ? null : published.current.chainHash === headHash;

      setState({
        kind: 'ready',
        total: totalEntries,
        headSequence,
        headHash,
        quick: { ok: !failure && endsAtHead && matchesPublished !== false, failure, verified: v.verified, endsAtHead, matchesPublished, fromStart },
      });
    } catch (e) {
      if (id === run.current) setState({ kind: 'error', message: normalizeApiError(e).message });
    }
  }, [cycle, officeId, closed, forced]);

  useEffect(() => {
    if (!enabled) return;
    void runQuick();
    return () => {
      run.current += 1;
      cancelled.current = true;
    };
  }, [enabled, runQuick]);

  const startFull = useCallback(async () => {
    if (!cycle || !officeId || state.kind !== 'ready') return;
    const id = run.current;
    cancelled.current = false;
    setFull(null);
    setFullError(null);
    const total = state.total;
    setProgress({ done: 0, total });
    const v = new ChainVerifier(cycle.id, officeId);
    let after = 0;
    try {
      for (;;) {
        const r = await auditApi.chain(officeId, cycle.id, after, FULL_PAGE);
        if (id !== run.current || cancelled.current) return setProgress(null);
        if (r.kind !== 'ok') return setFullError('The audit data is no longer available.');
        const page: ChainPage = r.page;
        const failure = v.feed(page.entries);
        setProgress({ done: v.verified, total });
        if (failure) break;
        if (!page.hasMore || page.entries.length === 0) break;
        after = page.entries[page.entries.length - 1].sequenceNumber;
        await tick(); // let the UI breathe between pages
      }
      const endsAtHead = v.endsAt(state.headSequence, state.headHash);
      const pub = published.current.counts;
      const differing = pub ? diffCounts(v.counts, pub) : [];
      setFull({
        ok: !v.failure && endsAtHead && differing.length === 0,
        failure: v.failure,
        verified: v.verified,
        endsAtHead,
        countsMatch: pub ? differing.length === 0 : null,
        differing,
        counts: v.counts,
      });
    } catch (e) {
      setFullError(normalizeApiError(e).message);
    } finally {
      setProgress(null);
    }
  }, [cycle, officeId, state]);

  const cancelFull = useCallback(() => {
    cancelled.current = true;
  }, []);

  return { state, full, progress, fullError, startFull, cancelFull, recheck: runQuick };
}

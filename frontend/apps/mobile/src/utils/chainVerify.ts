import { sha256Hex } from './sha256';

/** The first entry's previousHash. Mirrors HashChainService.GENESIS_HASH on the server. */
export const GENESIS_HASH = '0'.repeat(64);

export interface ChainEntry {
  sequenceNumber: number;
  candidateId: string;
  aggregateCount: number;
  previousHash: string;
  currentHash: string;
  updatedAt: string;
}

/** Same canonical text as HashChainServiceImpl.computeHash: cycle|office|candidate|count|previousHash. */
export function computeEntryHash(
  electionCycleId: string,
  officeId: string,
  candidateId: string,
  aggregateCount: number,
  previousHash: string,
): string {
  return sha256Hex(
    `${electionCycleId.toLowerCase()}|${officeId.toLowerCase()}|${candidateId.toLowerCase()}|${aggregateCount}|${previousHash}`,
  );
}

export type FailureReason =
  /** An entry is missing, repeated or out of order. */
  | 'SEQUENCE_GAP'
  /** An entry does not point at the hash of the entry before it (or, at the start, at the genesis hash). */
  | 'PREVIOUS_MISMATCH'
  /** The stored hash is not what the entry's contents hash to: the entry was altered. */
  | 'HASH_MISMATCH'
  /** A candidate's count jumped by something other than +1: an entry was forged, even with a valid hash. */
  | 'COUNT_JUMP';

export interface Failure {
  reason: FailureReason;
  atSequence: number;
}

export interface Start {
  /** Sequence number the next entry must have. 1 = verifying from the very start of the chain. */
  nextSequence: number;
  /**
   * The hash the next entry must point at. Use GENESIS_HASH when nextSequence is 1, or the last hash of the
   * previous page. null = a window taken from the middle: the first entry's previousHash is accepted as the
   * anchor (internal consistency only, not proof back to the start).
   */
  expectedPrevious: string | null;
}

/**
 * Walks a tally hash chain, one page at a time. Call feed() for each page in order; it stops at the first
 * problem. Nothing here trusts the server: every hash is recomputed on the phone.
 */
export class ChainVerifier {
  verified = 0;
  nextSequence: number;
  lastHash: string | null;
  /** True when the walk began at the real start (sequence 1, genesis hash). */
  readonly anchoredAtStart: boolean;
  /** Last aggregateCount seen per candidate: the candidate's count at the end of what was walked. */
  readonly counts: Record<string, number> = {};
  failure: Failure | null = null;

  private expectedPrevious: string | null;
  private firstEntry: boolean;

  constructor(
    private readonly electionCycleId: string,
    private readonly officeId: string,
    start: Start = { nextSequence: 1, expectedPrevious: GENESIS_HASH },
  ) {
    this.nextSequence = start.nextSequence;
    this.expectedPrevious = start.expectedPrevious;
    this.anchoredAtStart = start.nextSequence === 1 && start.expectedPrevious === GENESIS_HASH;
    this.lastHash = start.expectedPrevious;
    this.firstEntry = true;
  }

  /** @returns the first failure, or null if every entry in this page checked out. */
  feed(entries: ChainEntry[]): Failure | null {
    if (this.failure) return this.failure;
    for (const e of entries) {
      const fail = this.check(e);
      if (fail) {
        this.failure = fail;
        return fail;
      }
      this.verified += 1;
    }
    return null;
  }

  private check(e: ChainEntry): Failure | null {
    const seq = e.sequenceNumber;
    const candidate = e.candidateId.toLowerCase();

    if (this.firstEntry && this.expectedPrevious === null) {
      // window from the middle: accept where it starts, then be strict from here on
      this.nextSequence = seq;
      this.expectedPrevious = e.previousHash;
    }
    this.firstEntry = false;

    if (seq !== this.nextSequence) return { reason: 'SEQUENCE_GAP', atSequence: seq };
    if (e.previousHash !== this.expectedPrevious) return { reason: 'PREVIOUS_MISMATCH', atSequence: seq };

    const recomputed = computeEntryHash(this.electionCycleId, this.officeId, candidate, e.aggregateCount, e.previousHash);
    if (recomputed !== e.currentHash) return { reason: 'HASH_MISMATCH', atSequence: seq };

    // Each entry is one more vote for one candidate. When we have walked from the start, a count that is not
    // exactly previous + 1 (or 1 on first sight) is a forgery even if its hash was recomputed to match.
    const seen = this.counts[candidate];
    if (seen !== undefined) {
      if (e.aggregateCount !== seen + 1) return { reason: 'COUNT_JUMP', atSequence: seq };
    } else if (this.anchoredAtStart && e.aggregateCount !== 1) {
      return { reason: 'COUNT_JUMP', atSequence: seq };
    }
    this.counts[candidate] = e.aggregateCount;

    this.nextSequence = seq + 1;
    this.expectedPrevious = e.currentHash;
    this.lastHash = e.currentHash;
    return null;
  }

  /**
   * After the last page: did the walk end exactly at the chain's real head, as reported by the server and
   * (independently) by the published results?
   */
  endsAt(headSequence: number, headHash: string): boolean {
    return !this.failure && this.nextSequence - 1 === headSequence && this.lastHash === headHash;
  }
}

/** Compare the counts recomputed from the chain with the published results. Returns the candidates that differ. */
export function diffCounts(
  fromChain: Record<string, number>,
  published: Record<string, number>,
): { candidateId: string; chain: number; published: number }[] {
  const ids = new Set([...Object.keys(fromChain), ...Object.keys(published)].map((s) => s.toLowerCase()));
  const lower = (m: Record<string, number>) => Object.fromEntries(Object.entries(m).map(([k, v]) => [k.toLowerCase(), v]));
  const a = lower(fromChain);
  const b = lower(published);
  const out: { candidateId: string; chain: number; published: number }[] = [];
  for (const id of ids) {
    const c = a[id] ?? 0;
    const p = b[id] ?? 0;
    if (c !== p) out.push({ candidateId: id, chain: c, published: p });
  }
  return out;
}

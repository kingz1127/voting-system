import type { Failure } from './chainVerify';
import { BYTES_PER_ENTRY } from '../hooks/useChainAudit';

/** Plain-language description of what a failed verification found. */
export function failureText(f: Failure): string {
  const n = f.atSequence;
  switch (f.reason) {
    case 'SEQUENCE_GAP':
      return `Entry #${n} is missing or out of order. A vote may have been removed or moved.`;
    case 'PREVIOUS_MISMATCH':
      return `Entry #${n} does not link to the entry before it. The chain was broken here.`;
    case 'HASH_MISMATCH':
      return `Entry #${n} was altered: its contents do not match its fingerprint.`;
    case 'COUNT_JUMP':
      return `Entry #${n} has an impossible count. It looks forged, even though its fingerprint was recalculated.`;
  }
}

export function shortHash(h: string): string {
  return h.length <= 20 ? h : `${h.slice(0, 8)}…${h.slice(-8)}`;
}

/** "about 3 MB" for a full download of `entries` entries. */
export function sizeEstimate(entries: number): string {
  const mb = (entries * BYTES_PER_ENTRY) / (1024 * 1024);
  if (mb < 0.1) return 'under 0.1 MB';
  return `about ${mb < 10 ? mb.toFixed(1) : Math.round(mb)} MB`;
}

/** Above this the app asks before downloading (mobile data). */
export const CONFIRM_ABOVE_ENTRIES = 20_000;

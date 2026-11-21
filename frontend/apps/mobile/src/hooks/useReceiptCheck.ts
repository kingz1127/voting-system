import { useCallback, useEffect, useRef, useState } from 'react';
import { auditApi } from '../api/auditApi';
import { normalizeApiError } from '../api/client';
import { receiptStore, type StoredReceipt } from '../services/secureStorage';

export type ReceiptStatus = 'checking' | 'counted' | 'pending' | 'withdrawn' | 'error';

/**
 * The voter's stored ballot receipts (token, contest, time: never the choice) and whether the tally counted each.
 * "pending" = not counted YET: the vote is processed asynchronously, so check again in a moment.
 */
export function useReceiptCheck(profileId: string | null, cycleId: string | null, enabled: boolean) {
  const [receipts, setReceipts] = useState<StoredReceipt[]>([]);
  const [status, setStatus] = useState<Record<string, ReceiptStatus>>({});
  const [loading, setLoading] = useState(false);
  const run = useRef(0);

  const check = useCallback(async () => {
    if (!profileId || !cycleId) return;
    const id = ++run.current;
    setLoading(true);
    try {
      const list = await receiptStore.list(profileId, cycleId);
      if (id !== run.current) return;
      setReceipts(list);
      setStatus(Object.fromEntries(list.map((r) => [r.ballotToken, 'checking' as ReceiptStatus])));
      await Promise.all(
        list.map(async (r) => {
          let s: ReceiptStatus;
          try {
            const res = await auditApi.receipt(r.ballotToken, cycleId);
            s = res.kind === 'withdrawn' ? 'withdrawn' : res.counted ? 'counted' : 'pending';
          } catch (e) {
            normalizeApiError(e);
            s = 'error';
          }
          if (id === run.current) setStatus((prev) => ({ ...prev, [r.ballotToken]: s }));
        }),
      );
    } finally {
      if (id === run.current) setLoading(false);
    }
  }, [profileId, cycleId]);

  useEffect(() => {
    if (enabled) void check();
  }, [enabled, check]);

  return { receipts, status, loading, recheck: check };
}

import { useCallback, useEffect, useRef, useState } from 'react';
import { ballotVoteApi } from '../api/ballotVoteApi';
import type { CandidateResponse, PartyResponse } from '../api/types.ballot';

/**
 * Enrichment for the ballot: parties once, candidate details (photo, manifesto)
 * per office on demand. Failures never block voting: the ballot response
 * already carries candidate id, name and partyId.
 */
export function useBallotExtras(enabled: boolean, activeOfficeId: string | null) {
  const [parties, setParties] = useState<Record<string, PartyResponse>>({});
  const [details, setDetails] = useState<Record<string, Record<string, CandidateResponse>>>({});
  const [partiesFailed, setPartiesFailed] = useState(false);
  const requested = useRef<Set<string>>(new Set());
  const partiesRequested = useRef(false);

  const loadParties = useCallback(() => {
    partiesRequested.current = true;
    setPartiesFailed(false);
    ballotVoteApi
      .parties()
      .then((list) => setParties(Object.fromEntries(list.map((p) => [p.id, p]))))
      .catch(() => {
        partiesRequested.current = false;
        setPartiesFailed(true);
      });
  }, []);

  useEffect(() => {
    if (enabled && !partiesRequested.current) loadParties();
  }, [enabled, loadParties]);

  useEffect(() => {
    if (!enabled || !activeOfficeId || requested.current.has(activeOfficeId)) return;
    requested.current.add(activeOfficeId);
    ballotVoteApi
      .candidates(activeOfficeId)
      .then((list) => setDetails((d) => ({ ...d, [activeOfficeId]: Object.fromEntries(list.map((c) => [c.id, c])) })))
      .catch(() => requested.current.delete(activeOfficeId)); // allow a retry on next visit
  }, [enabled, activeOfficeId]);

  return { parties, details, partiesFailed, retryParties: loadParties };
}

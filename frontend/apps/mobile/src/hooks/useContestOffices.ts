import { useEffect, useState } from 'react';
import { liveApi } from '../api/liveApi';
import type { OfficeOnBallot } from '../api/types.hub';
import type { useVoterHub } from './useVoterHub';

type Hub = ReturnType<typeof useVoterHub>;

/** The voter's own contests; otherwise the national ones (e.g. an application still under review). */
export function useContestOffices(hub: Hub): { offices: OfficeOnBallot[]; failed: boolean } {
  const { profile, cycle, ballot } = hub;
  const cyc = cycle.data;
  const own = ballot.data?.offices ?? [];
  const [fallback, setFallback] = useState<OfficeOnBallot[]>([]);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    if (!cyc || own.length > 0 || profile.status === 'loading') return;
    liveApi
      .offices(cyc.id, 'NATIONAL')
      .then((list) =>
        setFallback(list.map((o) => ({ officeId: o.id, officeType: o.type, jurisdictionValue: o.jurisdictionValue, hasVoted: false, candidates: [] }))),
      )
      .catch(() => setFailed(true));
  }, [cyc, own.length, profile.status]);

  return { offices: own.length > 0 ? own : fallback, failed };
}

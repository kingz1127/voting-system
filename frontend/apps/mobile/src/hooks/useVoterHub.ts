import { useCallback, useEffect, useRef, useState } from 'react';
import { hubApi } from '../api/hubApi';
import { normalizeApiError } from '../api/client';
import type { VoterProfileResponse } from '../api/types.registration';
import type { BallotResponse, ElectionCycleResponse, TurnoutStatsResponse } from '../api/types.hub';

export interface Section<T> {
  status: 'idle' | 'loading' | 'ready' | 'error';
  data: T | null;
  error: string | null;
  httpStatus?: number;
}

const idle = <T,>(): Section<T> => ({ status: 'idle', data: null, error: null });
const loading = <T,>(prev?: Section<T>): Section<T> => ({ status: 'loading', data: prev?.data ?? null, error: null });

/** ACTIVE first, else the soonest SCHEDULED, else the most recently ended. */
export function pickCycle(cycles: ElectionCycleResponse[]): ElectionCycleResponse | null {
  if (cycles.length === 0) return null;
  const by = (s: ElectionCycleResponse['status']) => cycles.filter((c) => c.status === s);
  const active = by('ACTIVE').sort((a, b) => a.endDateTime.localeCompare(b.endDateTime));
  if (active.length) return active[0];
  const sched = by('SCHEDULED').sort((a, b) => a.startDateTime.localeCompare(b.startDateTime));
  if (sched.length) return sched[0];
  return by('CLOSED').sort((a, b) => b.endDateTime.localeCompare(a.endDateTime))[0] ?? null;
}

/**
 * Loads each hub section independently so one failing call never blanks the page.
 * profile -> (elections in parallel) -> ballot + turnout once their inputs exist.
 */
export function useVoterHub() {
  const [profile, setProfile] = useState<Section<VoterProfileResponse>>(idle);
  const [cycle, setCycle] = useState<Section<ElectionCycleResponse | null>>(idle);
  const [ballot, setBallot] = useState<Section<BallotResponse>>(idle);
  const [turnout, setTurnout] = useState<Section<TurnoutStatsResponse>>(idle);
  const [refreshing, setRefreshing] = useState(false);
  const run = useRef(0);

  const load = useCallback(async (isRefresh = false) => {
    const id = ++run.current;
    const live = () => id === run.current;
    if (isRefresh) setRefreshing(true);
    setProfile((p) => loading(p));
    setCycle((c) => loading(c));
    setBallot((b) => (b.status === 'ready' ? b : idle()));
    setTurnout((t) => loading(t));

    const profileP = hubApi.me();
    const cyclesP = hubApi.elections();

    // profile
    let me: VoterProfileResponse | null = null;
    try {
      me = await profileP;
      if (live()) setProfile({ status: 'ready', data: me, error: null });
    } catch (e) {
      const n = normalizeApiError(e);
      if (live()) setProfile({ status: 'error', data: null, error: n.message, httpStatus: n.status });
    }

    // turnout (needs the voter's state/LGA)
    if (me) {
      hubApi
        .turnout(me.registeredState, me.registeredLga)
        .then((d) => live() && setTurnout({ status: 'ready', data: d, error: null }))
        .catch((e) => live() && setTurnout({ status: 'error', data: null, error: normalizeApiError(e).message }));
    } else if (live()) {
      setTurnout(idle());
    }

    // election cycle -> ballot
    try {
      const cycles = await cyclesP;
      const picked = pickCycle(cycles);
      if (live()) setCycle({ status: 'ready', data: picked, error: null });
      if (picked && me?.verificationStatus === 'APPROVED') {
        setBallot((b) => loading(b));
        try {
          const b = await hubApi.ballot(picked.id);
          if (live()) setBallot({ status: 'ready', data: b, error: null });
        } catch (e) {
          const n = normalizeApiError(e);
          if (live()) setBallot({ status: 'error', data: null, error: n.message, httpStatus: n.status });
        }
      } else if (live()) {
        setBallot(idle());
      }
    } catch (e) {
      const n = normalizeApiError(e);
      if (live()) {
        setCycle({ status: 'error', data: null, error: n.message, httpStatus: n.status });
        setBallot(idle());
      }
    }
    if (live()) setRefreshing(false);
  }, []);

  useEffect(() => {
    load();
    return () => {
      run.current++; // ignore in-flight results after unmount
    };
  }, [load]);

  return { profile, cycle, ballot, turnout, refreshing, reload: () => load(true), retry: () => load(false) };
}

import { useEffect, useState } from 'react';

export interface Countdown {
  days: number;
  hours: number;
  minutes: number;
  seconds: number;
  done: boolean;
}

/** Live countdown to an ISO instant, computed from the clock each tick (no drift). */
export function useCountdown(targetIso: string | null | undefined): Countdown {
  const target = targetIso ? new Date(targetIso).getTime() : NaN;
  const calc = () => {
    if (Number.isNaN(target)) return 0;
    return Math.max(0, Math.floor((target - Date.now()) / 1000));
  };
  const [left, setLeft] = useState(calc);

  useEffect(() => {
    setLeft(calc());
    if (Number.isNaN(target)) return;
    const t = setInterval(() => {
      const s = calc();
      setLeft(s);
      if (s <= 0) clearInterval(t);
    }, 1000);
    return () => clearInterval(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [target]);

  return {
    days: Math.floor(left / 86400),
    hours: Math.floor((left % 86400) / 3600),
    minutes: Math.floor((left % 3600) / 60),
    seconds: left % 60,
    done: left <= 0,
  };
}

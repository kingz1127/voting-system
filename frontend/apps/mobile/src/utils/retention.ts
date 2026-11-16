/**
 * Live results stay available for this long after an election closes BY ITSELF
 * (timed out). Mirrors live-results `app.live-results.retention-after-close`
 * (default P7D): keep the two in sync.
 */
export const RESULTS_RETENTION_DAYS = 7;

export function resultsAvailableUntil(cycle: { closedAt: string | null; endDateTime: string }): Date {
  const base = new Date(cycle.closedAt ?? cycle.endDateTime).getTime();
  return new Date(base + RESULTS_RETENTION_DAYS * 24 * 3600 * 1000);
}

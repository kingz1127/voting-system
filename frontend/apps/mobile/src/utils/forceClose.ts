/** Must equal StepUpToken.ACTION_ELECTION_FORCE_CLOSE on the server. */
export const STEP_UP_ACTION = 'ELECTION_FORCE_CLOSE';
export const REASON_MIN = 10;
export const REASON_MAX = 500; // ForceCloseRequest: @NotBlank @Size(max = 500)

/** What the Super Admin must type to unlock the button, e.g. "CLOSE 2027". */
export function confirmPhrase(year: number): string {
  return `CLOSE ${year}`;
}

export function phraseMatches(typed: string, year: number): boolean {
  return typed.trim().replace(/\s+/g, ' ').toUpperCase() === confirmPhrase(year);
}

export function reasonError(reason: string): string | null {
  const t = reason.trim();
  if (t.length < REASON_MIN) return `Give a clear reason (at least ${REASON_MIN} characters). It is shown publicly.`;
  if (t.length > REASON_MAX) return `The reason is too long (max ${REASON_MAX} characters).`;
  return null;
}

/** Everything the four safeguards must satisfy before the hold button is enabled. */
export function canForceClose(reason: string, typed: string, year: number, password: string): boolean {
  return reasonError(reason) === null && phraseMatches(typed, year) && password.length > 0;
}

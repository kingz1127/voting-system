/** Server rule (ChangePasswordRequest / RecoveryCompleteRequest): 12-128 chars. */
export const PASSWORD_MIN = 12;
export const PASSWORD_MAX = 128;

export function validateNewPassword(pw: string, confirm: string): { newPassword?: string; confirm?: string } {
  const e: { newPassword?: string; confirm?: string } = {};
  if (pw.length < PASSWORD_MIN) e.newPassword = `Use at least ${PASSWORD_MIN} characters.`;
  else if (pw.length > PASSWORD_MAX) e.newPassword = `Use at most ${PASSWORD_MAX} characters.`;
  if (confirm !== pw) e.confirm = 'Passwords do not match.';
  return e;
}

/** 0-4 guidance score for the meter (the server only enforces length). */
export function passwordScore(pw: string): number {
  if (pw.length < PASSWORD_MIN) return pw.length === 0 ? 0 : 1;
  let s = 2;
  const classes = [/[a-z]/, /[A-Z]/, /\d/, /[^A-Za-z0-9]/].filter((r) => r.test(pw)).length;
  if (classes >= 3) s += 1;
  if (pw.length >= 16 && classes >= 3) s += 1;
  return Math.min(s, 4);
}

export function formatDuration(totalSeconds: number): string {
  const s = Math.max(0, Math.floor(totalSeconds));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  const sec = s % 60;
  if (h > 0) return `${h}h ${String(m).padStart(2, '0')}m`;
  return `${m}m ${String(sec).padStart(2, '0')}s`;
}

import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { changePasswordApi } from '../../api/changePasswordApi';
import { normalizeApiError, refreshSession } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { config } from '../../constants/config';

/**
 * Change password. Required on first login for invited admins & support staff
 * (when `requiresPasswordChange: true` on the login response).
 */
export function ChangePasswordPage() {
  const reduce = useReducedMotion();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);
  const setRequiresPasswordChange = useAuthStore((s) => s.setRequiresPasswordChange);
  const logout = useAuthStore((s) => s.logout);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  function validate(): boolean {
    const errs: Record<string, string> = {};
    if (!currentPassword) errs.currentPassword = 'Enter your current password.';
    if (newPassword.length < 12) {
      errs.newPassword = 'New password must be at least 12 characters.';
    }
    if (newPassword !== confirmPassword) {
      errs.confirmPassword = 'Passwords do not match.';
    }
    setFieldErrors(errs);
    return Object.keys(errs).length === 0;
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting) return;
    setFormError(null);
    if (!validate()) return;

    setSubmitting(true);
    try {
      await changePasswordApi.changePassword({ currentPassword, newPassword });

      // Rotate tokens so the next request is accepted.
      try {
        await refreshSession();
      } catch {
        logout();
        navigate('/login', { replace: true });
        return;
      }

      setRequiresPasswordChange(false);

      if (!user) {
        navigate('/login', { replace: true });
        return;
      }

      const isSupport =
        (user.role as string) === 'SUPPORT' ||
        user.email?.toLowerCase().includes('support') ||
        user.email?.toLowerCase().startsWith('verify');

      // ── REDIRECT BY EXACT ROLE ──
      if (user.role === 'SUPER_ADMIN') {
        navigate('/super-admin', { replace: true });
      } else if (isSupport) {
        navigate('/support/dashboard', { replace: true });
      } else if (user.role === 'ADMIN') {
        navigate('/admin', { replace: true });
      } else {
        navigate('/voter/ballot', { replace: true });
      } // <── This closing brace was missing!
    } catch (err) {
      const norm = normalizeApiError(err);
      if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
      setFormError(norm.message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <motion.main
      id="main"
      initial={reduce ? false : { opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
      className="min-h-screen grid place-items-center p-4 bg-background dark:bg-surface-dark transition-colors"
    >
      <div className="w-full max-w-md flex flex-col gap-4">
        <header>
          <p className="m-0 text-primary text-xs uppercase tracking-wider font-semibold">
            Required
          </p>
          <h1 className="m-0 text-3xl font-bold text-text dark:text-white">Change your password</h1>
          <p className="mt-1 text-sm text-text-muted dark:text-gray-400">
            You must set a new permanent password before continuing. Your account was created with a temporary password.
          </p>
        </header>

        <Disclaimer compact />

        <form onSubmit={onSubmit} noValidate className="flex flex-col gap-3">
          <TextInput
            label="Current password"
            name="currentPassword"
            type="password"
            autoComplete="current-password"
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            error={fieldErrors.currentPassword}
            disabled={submitting}
            required
          />
          <TextInput
            label="New password"
            name="newPassword"
            type="password"
            autoComplete="new-password"
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            error={fieldErrors.newPassword}
            hint="At least 12 characters."
            disabled={submitting}
            required
          />
          <TextInput
            label="Confirm new password"
            name="confirmPassword"
            type="password"
            autoComplete="new-password"
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            error={fieldErrors.confirmPassword}
            disabled={submitting}
            required
          />

          {formError && (
            <div
              role="alert"
              className="rounded-md border border-danger bg-danger-subtle p-3 text-sm text-danger"
            >
              {formError}
            </div>
          )}

          <Button type="submit" loading={submitting} fullWidth>
            {submitting ? 'Updating…' : 'Update password & proceed'}
          </Button>
        </form>

        <p className="text-xs text-text-muted dark:text-gray-400 text-center">
          Trouble signing in? Contact{' '}
          <a href={`mailto:${config.supportEmail}`} className="text-primary hover:underline">
            {config.supportEmail}
          </a>
          .
        </p>
      </div>
    </motion.main>
  );
}
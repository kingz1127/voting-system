import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { authApi } from '../api/authApi';
import { normalizeApiError } from '../api/client';
import { useAuthStore } from '../store/authStore';
import { getDeviceId } from '../services/deviceId';
import { Button } from '../components/Button';
import { TextInput } from '../components/TextInput';
import { Disclaimer } from '../components/Disclaimer';
import { config } from '../constants/config';

export function LoginPage() {
  const reduce = useReducedMotion();
  const navigate = useNavigate();
  const applyLogin = useAuthStore((s) => s.applyLogin);

  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  function validate(): boolean {
    const errs: Record<string, string> = {};
    if (!loginId.trim()) errs.loginId = 'Enter your Voter ID.';
    if (!password) errs.password = 'Enter your password.';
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
      const res = await authApi.login({
        loginId: loginId.trim(),
        password,
        deviceId: getDeviceId(),
        forceLogout: true,
      });
      applyLogin(res);

      if (res.requiresPasswordChange) {
        navigate('/auth/change-password', { replace: true });
        return;
      }
      if (res.role === 'VOTER') {
        navigate('/voter/ballot', { replace: true });
      } else {
        // Obscurity guard: Never confirm admin credentials here
        setFormError('Sign in failed. Check your voter credentials or apply for registration.');
      }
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
      className="min-h-[calc(100vh-180px)] grid place-items-center p-4"
    >
      <div className="w-full max-w-md flex flex-col gap-5 bg-white dark:bg-surface-raisedDark p-6 sm:p-8 rounded-lg border border-border dark:border-surface-borderDark shadow-sm">
        <header>
          <div className="inline-block px-2.5 py-0.5 rounded-pill bg-primary-subtle dark:bg-primary-darkSubtle text-primary font-bold text-xs uppercase tracking-wider mb-2">
            Voter Sign In
          </div>
          <h1 className="m-0 text-3xl font-extrabold text-text dark:text-white tracking-tight">
            Cast Your Vote
          </h1>
          <p className="mt-1 text-sm text-text-muted dark:text-gray-400">
            Sign in with your issued Voter ID credentials.
          </p>
        </header>

        <Disclaimer compact />

        <form onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
          <TextInput
            label="Voter ID"
            name="loginId"
            autoComplete="username"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            value={loginId}
            onChange={(e) => setLoginId(e.target.value)}
            error={fieldErrors.loginId}
            hint="Format: VTR-YYYY-XXXXXX (issued via email after approval)"
            disabled={submitting}
            required
          />
          <TextInput
            label="Password"
            name="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            error={fieldErrors.password}
            disabled={submitting}
            required
          />

          {formError && (
            <div role="alert" className="rounded-md border border-danger bg-danger-subtle p-3 text-sm text-danger">
              {formError}
            </div>
          )}

          <Button type="submit" loading={submitting} fullWidth className="py-3 text-base">
            {submitting ? 'Authenticating…' : 'Sign in as voter'}
          </Button>
        </form>

        <hr className="border-t border-border dark:border-surface-borderDark my-1" />

        <div className="text-center text-sm text-text-muted dark:text-gray-400 flex flex-col gap-2.5">
          <p className="m-0">
            Don't have a Voter ID yet?{' '}
            <Link to="/register" className="text-primary font-bold hover:underline">
              Apply to Register
            </Link>
          </p>
          <p className="m-0 text-xs">
            Forgot password?{' '}
            <Link to="/recovery" className="text-primary font-medium hover:underline">
              Recover your account
            </Link>
          </p>
          <p className="m-0 text-xs text-text-muted dark:text-gray-500 pt-2 border-t border-border dark:border-surface-borderDark">
            Support contact: {config.supportEmail}
          </p>
        </div>
      </div>
    </motion.main>
  );
}
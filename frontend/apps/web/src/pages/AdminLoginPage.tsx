import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { authApi } from '../api/authApi';
import { adminApi } from '../api/adminApi';
import { decodeJwt } from '../api/jwt';
import { normalizeApiError } from '../api/client';
import { useAuthStore } from '../store/authStore';
import { getDeviceId } from '../services/deviceId';
import { Button } from '../components/Button';
import { TextInput } from '../components/TextInput';
import { Disclaimer } from '../components/Disclaimer';
import { config } from '../constants/config';

export function AdminLoginPage() {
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
    if (!loginId.trim()) errs.loginId = 'Enter your email or login ID.';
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

      if (res.role === 'VOTER') {
        setFormError('This account is a voter account. Please use the voter sign-in.');
        return;
      }

      // Check if assignments designate this account as Support
      let isSupport = loginId.trim().toLowerCase().includes('support');
      if (res.role === 'ADMIN' && !isSupport) {
        try {
          const claims = decodeJwt(res.accessToken);
          const assignments = await adminApi.assignmentsFor(claims.id);
          isSupport = assignments.some(
            (a) => a.notes?.includes('SUPPORT') || a.scopeValue === 'NATIONAL'
          );
        } catch {
          // If assignment lookup fails, proceed with default
        }
      }

      const subRole = isSupport ? 'SUPPORT' : 'ADMIN';
      applyLogin(res, loginId.trim(), subRole);

      if (res.requiresPasswordChange) {
        navigate('/auth/change-password', { replace: true });
        return;
      }

      if (res.role === 'SUPER_ADMIN') {
        navigate('/super-admin', { replace: true });
      } else if (isSupport) {
        navigate('/support/dashboard', { replace: true });
      } else {
        navigate('/admin', { replace: true });
      }
    } catch (err) {
      const norm = normalizeApiError(err);
      if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
      setFormError(norm.message);
    } finally {
      setSubmitting(false);
    }
  } // <── This closing brace was missing!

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
            Administrative & Support Portal
          </p>
          <h1 className="m-0 text-3xl font-bold text-text dark:text-white">Admin sign in</h1>
          <p className="mt-1 text-sm text-text-muted dark:text-gray-400">
            For Super Admin, Support Staff, and Scoped Admins.
          </p>
        </header>

        <Disclaimer compact />

        <form onSubmit={onSubmit} noValidate className="flex flex-col gap-3">
          <TextInput
            label="Email or login ID"
            name="loginId"
            autoComplete="username"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            value={loginId}
            onChange={(e) => setLoginId(e.target.value)}
            error={fieldErrors.loginId}
            hint="Enter your official staff email or username."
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

          <Button type="submit" loading={submitting} fullWidth>
            {submitting ? 'Signing in…' : 'Sign in to workspace'}
          </Button>
        </form>

        <hr className="border-t border-border dark:border-surface-borderDark my-1" />

        <div className="text-center text-sm text-text-muted dark:text-gray-400 flex flex-col gap-2">
          <p className="m-0">
            <Link to="/login" className="text-primary font-medium hover:underline">
              ← Back to voter sign in
            </Link>
          </p>
          <p className="m-0 text-xs">
            Lost your credentials? Contact{' '}
            <a href={`mailto:${config.supportEmail}`} className="text-primary hover:underline">
              {config.supportEmail}
            </a>
            .
          </p>
        </div>
      </div>
    </motion.main>
  );
}
import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { recoveryApi, type RecoveryCompleteResponse } from '../../api/recoveryApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { RecoveryWizardShell } from './RecoveryWizardShell';

export function RecoveryCompletePage() {
  const { recoveryId } = useParams<{ recoveryId: string }>();
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [coolingOff, setCoolingOff] = useState(false);
  const [success, setSuccess] = useState<RecoveryCompleteResponse | null>(null);

  function validate(): boolean {
    const errs: Record<string, string> = {};
    if (newPassword.length < 12) {
      errs.newPassword = 'Password must be at least 12 characters.';
    }
    if (newPassword !== confirmPassword) {
      errs.confirmPassword = 'Passwords do not match.';
    }
    setFieldErrors(errs);
    return Object.keys(errs).length === 0;
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (!recoveryId || submitting) return;
    setFormError(null);
    setCoolingOff(false);
    if (!validate()) return;

    setSubmitting(true);
    try {
      const res = await recoveryApi.complete({ recoveryId, newPassword });
      setSuccess(res);
    } catch (err) {
      const norm = normalizeApiError(err);
      if (norm.status === 409) {
        setCoolingOff(true);
        return;
      }
      if (norm.status === 404) {
        setFormError('This recovery link is no longer valid.');
        return;
      }
      if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
      setFormError(norm.message);
    } finally {
      setSubmitting(false);
    }
  }

  if (!recoveryId) {
    return (
      <RecoveryWizardShell
        step={4}
        title="Recovery link missing"
        intro="Open the recovery link from your email, or start again."
        backTo="/recovery"
      >
        <p className="m-0 text-sm text-text-muted">
          <Link to="/recovery" className="text-primary">
            Restart recovery →
          </Link>
        </p>
      </RecoveryWizardShell>
    );
  }

  if (success) {
    return (
      <RecoveryWizardShell
        step={4}
        title="Password reset complete"
        intro={success.message || 'Your password has been reset and all existing sessions were invalidated.'}
      >
        <div
          role="status"
          className="rounded-md border border-success bg-success-subtle p-3 text-sm text-success"
        >
          You can now sign in with your new password. Any other devices
          signed into this account have been signed out.
        </div>
        <Link to="/login" className="btn-primary inline-flex items-center justify-center">
          Continue to sign in
        </Link>
      </RecoveryWizardShell>
    );
  }

  return (
    <RecoveryWizardShell
      step={4}
      title="Set a new password"
      intro="Choose a strong password of at least 12 characters. All existing sessions will be signed out when you finish."
      backTo={`/recovery/${recoveryId}/biometric`}
    >
      <form onSubmit={onSubmit} noValidate className="flex flex-col gap-3">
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

        {coolingOff && (
          <div
            role="alert"
            className="rounded-md border border-warning bg-warning-subtle p-3 text-sm text-warning"
          >
            Your 24-hour cooling-off period has not elapsed yet. Please
            try again after it ends. This protects you from a fraudulent
            recovery being completed without your notice.
          </div>
        )}
        {formError && (
          <div
            role="alert"
            className="rounded-md border border-danger bg-danger-subtle p-3 text-sm text-danger"
          >
            {formError}
          </div>
        )}

        <Button type="submit" loading={submitting} fullWidth>
          {submitting ? 'Resetting password…' : 'Reset password'}
        </Button>
      </form>
    </RecoveryWizardShell>
  );
}
import React, { useState } from 'react';
import { Pressable, Text } from 'react-native';
import { useDispatch } from 'react-redux';
import { normalizeApiError, refreshSession, setAccessTokenInMemory } from '../../api/client';
import { authApi } from '../../api/authApi';
import { passwordApi } from '../../api/recoveryApi';
import { loggedOut, mustChangePasswordSet } from '../../store/authSlice';
import { AuthScaffold, GlassCard, Notice } from '../../components/AuthScaffold';
import { ActionButton } from '../../components/ActionButton';
import { Field } from '../../components/Field';
import { PasswordStrength } from '../../components/PasswordStrength';
import { colors } from '../../theme';
import { validateNewPassword } from '../../utils/password';

interface Props {
  /** First-login gate: cannot be dismissed, offers sign out instead of back. */
  forced?: boolean;
  /** Called after a successful change (voluntary mode). */
  onDone?: () => void;
  onBack?: () => void;
}

export function ChangePasswordScreen({ forced = false, onDone, onBack }: Props) {
  const dispatch = useDispatch();
  const [current, setCurrent] = useState('');
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [errors, setErrors] = useState<{ currentPassword?: string; newPassword?: string; confirm?: string }>({});
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit() {
    if (busy) return;
    setError(null);
    const e: typeof errors = { ...validateNewPassword(password, confirm) };
    if (!current) e.currentPassword = 'Enter your current password.';
    else if (current === password) e.newPassword = 'New password must be different from the current one.';
    setErrors(e);
    if (e.currentPassword || e.newPassword || e.confirm) return;

    setBusy(true);
    try {
      await passwordApi.change({ currentPassword: current, newPassword: password });
    } catch (err) {
      const n = normalizeApiError(err);
      if (n.status === 400 && /current password/i.test(n.message)) setErrors({ currentPassword: n.message });
      else if (n.status === 400 && n.fieldErrors?.newPassword) setErrors({ newPassword: n.fieldErrors.newPassword });
      else setError(n.message);
      setBusy(false);
      return;
    }

    // Password is changed. The server does NOT issue new tokens, so rotate them
    // now; otherwise the JWT keeps its firstLogin claim.
    try {
      await refreshSession();
    } catch {
      await authApi.logout().catch(() => undefined);
      setAccessTokenInMemory(null);
      dispatch(loggedOut());
      return;
    }
    setCurrent('');
    setPassword('');
    setConfirm('');
    setBusy(false);
    if (forced) dispatch(mustChangePasswordSet(false));
    else onDone?.();
  }

  async function signOut() {
    await authApi.logout().catch(() => undefined);
    setAccessTokenInMemory(null);
    dispatch(loggedOut());
  }

  return (
    <AuthScaffold
      title={forced ? 'Choose a new password' : 'Change password'}
      subtitle={
        forced
          ? 'You signed in with a temporary password. Set your own to continue.'
          : 'Enter your current password, then choose a new one.'
      }
      icon="lock_reset"
      onBack={forced ? undefined : onBack}
      footer={
        forced ? (
          <Pressable onPress={signOut} style={{ minHeight: 44, justifyContent: 'center' }} accessibilityRole="button">
            <Text style={{ color: colors.textMuted, fontSize: 13, fontWeight: '600' }}>Sign out</Text>
          </Pressable>
        ) : undefined
      }
    >
      <GlassCard>
        <Field
          label={forced ? 'Temporary password' : 'Current password'}
          icon="lock_open"
          value={current}
          onChangeText={setCurrent}
          error={errors.currentPassword}
          revealable
          autoCapitalize="none"
          autoComplete="password"
          textContentType="password"
          editable={!busy}
        />
        <Field
          label="New password"
          icon="lock"
          value={password}
          onChangeText={setPassword}
          error={errors.newPassword}
          revealable
          autoCapitalize="none"
          autoComplete="new-password"
          textContentType="newPassword"
          editable={!busy}
        />
        <PasswordStrength value={password} />
        <Field
          label="Confirm new password"
          icon="lock"
          value={confirm}
          onChangeText={setConfirm}
          error={errors.confirm}
          revealable
          autoCapitalize="none"
          autoComplete="new-password"
          textContentType="newPassword"
          editable={!busy}
          returnKeyType="go"
          onSubmitEditing={submit}
        />
        {!!error && <Notice icon="info" tone="danger">{error}</Notice>}
        <ActionButton label={forced ? 'Save and continue' : 'Update password'} icon="check" loading={busy} onPress={submit} />
      </GlassCard>
    </AuthScaffold>
  );
}

/** Route wrapper for the voluntary flow (add to a stack from Profile/Settings). */
export function ChangePasswordRoute({ navigation }: { navigation: { goBack: () => void } }) {
  return <ChangePasswordScreen onBack={() => navigation.goBack()} onDone={() => navigation.goBack()} />;
}

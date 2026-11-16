import React, { useEffect, useState } from 'react';
import { Text, View } from 'react-native';
import Animated, { ZoomIn } from 'react-native-reanimated';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { normalizeApiError } from '../../api/client';
import { recoveryApi } from '../../api/recoveryApi';
import { recoveryStore, type PendingRecovery } from '../../services/secureStorage';
import { AuthScaffold, GlassCard, Notice } from '../../components/AuthScaffold';
import { ActionButton } from '../../components/ActionButton';
import { Field } from '../../components/Field';
import { Icon } from '../../components/Icon';
import { PasswordStrength } from '../../components/PasswordStrength';
import { colors } from '../../theme';
import { formatDuration, validateNewPassword } from '../../utils/password';
import type { AuthStackParamList } from '../../navigation/AuthStack';
import { RECOVERY_STEPS } from './ForgotPasswordScreen';

type Props = NativeStackScreenProps<AuthStackParamList, 'RecoveryComplete'>;

/** Default cooling-off on the server (app.recovery.cooling-off = PT24H). Display estimate only. */
const ESTIMATE_MS = 24 * 3600 * 1000;

export function RecoveryCompleteScreen({ navigation }: Props) {
  const [pending, setPending] = useState<PendingRecovery | null>(null);
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [errors, setErrors] = useState<{ newPassword?: string; confirm?: string }>({});
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [dead, setDead] = useState(false);
  const [done, setDone] = useState(false);
  /** Authoritative remaining seconds, from the server's 409 (Retry-After). */
  const [remaining, setRemaining] = useState<number | null>(null);

  useEffect(() => {
    recoveryStore.get().then((p) => {
      if (!p) navigation.replace('ForgotPassword');
      else setPending(p);
    });
  }, [navigation]);

  useEffect(() => {
    if (remaining === null || remaining <= 0) return;
    const t = setInterval(() => setRemaining((r) => (r === null ? r : Math.max(0, r - 1))), 1000);
    return () => clearInterval(t);
  }, [remaining !== null && remaining > 0]); // eslint-disable-line react-hooks/exhaustive-deps

  const estimateLeft =
    pending?.deviceConfirmedAt !== undefined ? Math.max(0, (pending.deviceConfirmedAt + ESTIMATE_MS - Date.now()) / 1000) : null;
  const waiting = remaining !== null && remaining > 0;

  async function submit() {
    if (!pending || busy || waiting) return;
    setError(null);
    const e = validateNewPassword(password, confirm);
    setErrors(e);
    if (e.newPassword || e.confirm) return;
    setBusy(true);
    try {
      await recoveryApi.complete({ recoveryId: pending.recoveryId, newPassword: password });
      await recoveryStore.clear();
      setPassword('');
      setConfirm('');
      setDone(true);
    } catch (err) {
      const n = normalizeApiError(err);
      if (n.status === 409 && n.retryAfterSeconds !== undefined) {
        setRemaining(n.retryAfterSeconds); // cooling-off not elapsed
      } else if (n.status === 404) {
        setDead(true);
        setError(n.message);
      } else {
        if (n.status === 400 && n.fieldErrors?.newPassword) setErrors({ newPassword: n.fieldErrors.newPassword });
        setError(n.message);
      }
    } finally {
      setBusy(false);
    }
  }

  async function startOver() {
    await recoveryStore.clear();
    navigation.replace('ForgotPassword');
  }

  function toLogin() {
    navigation.reset({ index: 0, routes: [{ name: 'VoterLogin' }] });
  }

  if (done) {
    return (
      <AuthScaffold title="Password reset" subtitle="Your password has been changed and all other sessions were signed out.">
        <GlassCard tone="success">
          <Animated.View entering={ZoomIn.duration(350)} style={{ alignItems: 'center', paddingVertical: 8 }}>
            <View style={{ width: 72, height: 72, borderRadius: 36, backgroundColor: colors.primaryContainer, alignItems: 'center', justifyContent: 'center' }}>
              <Icon name="check" size={40} color={colors.textOnContainer} />
            </View>
          </Animated.View>
          <ActionButton label="Sign in" icon="lock_open" onPress={toLogin} />
        </GlassCard>
      </AuthScaffold>
    );
  }

  return (
    <AuthScaffold
      title="Set a new password"
      subtitle="After the waiting period you can choose a new password."
      icon="lock_reset"
      onBack={() => navigation.navigate('VoterLogin')}
      track={{ labels: RECOVERY_STEPS, current: 3 }}
    >
      {waiting ? (
        <GlassCard tone="info">
          <View style={{ alignItems: 'center', gap: 4 }}>
            <Icon name="hourglass_top" size={28} color={colors.secondary} />
            <Text style={{ color: colors.textMuted, fontSize: 12 }}>You can reset your password in</Text>
            <Text style={{ color: colors.secondary, fontSize: 32, fontWeight: '800' }}>{formatDuration(remaining ?? 0)}</Text>
            <Text style={{ color: colors.textMuted, fontSize: 12, textAlign: 'center' }}>
              This waiting period protects you if someone else started the recovery. You can close the app and come back.
            </Text>
          </View>
        </GlassCard>
      ) : (
        estimateLeft !== null &&
        estimateLeft > 0 && (
          <Notice icon="schedule">
            Estimated wait: about {formatDuration(estimateLeft)}. If you try before then, we will show the exact time left.
          </Notice>
        )
      )}

      <GlassCard>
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
          editable={!busy && !dead}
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
          editable={!busy && !dead}
          returnKeyType="go"
          onSubmitEditing={submit}
        />
        {!!error && <Notice icon="info" tone="danger">{error}</Notice>}
        {dead ? (
          <ActionButton label="Start over" icon="refresh" onPress={startOver} />
        ) : (
          <ActionButton label={waiting ? 'Waiting period active' : 'Reset password'} icon="lock_reset" loading={busy} disabled={waiting} onPress={submit} />
        )}
      </GlassCard>
    </AuthScaffold>
  );
}

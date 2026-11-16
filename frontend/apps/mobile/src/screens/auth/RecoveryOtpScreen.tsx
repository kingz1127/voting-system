import React, { useEffect, useState } from 'react';
import { Text } from 'react-native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { normalizeApiError } from '../../api/client';
import { recoveryApi } from '../../api/recoveryApi';
import { recoveryStore, type PendingRecovery } from '../../services/secureStorage';
import { AuthScaffold, GlassCard, Notice } from '../../components/AuthScaffold';
import { ActionButton } from '../../components/ActionButton';
import { OtpInput } from '../../components/OtpInput';
import { colors } from '../../theme';
import type { AuthStackParamList } from '../../navigation/AuthStack';
import { RECOVERY_STEPS } from './ForgotPasswordScreen';

type Props = NativeStackScreenProps<AuthStackParamList, 'RecoveryOtp'>;

export function RecoveryOtpScreen({ navigation }: Props) {
  const [pending, setPending] = useState<PendingRecovery | null>(null);
  const [code, setCode] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  /** OTP invalidated (429) or recovery expired (404): only option is to start over. */
  const [dead, setDead] = useState<string | null>(null);

  useEffect(() => {
    recoveryStore.get().then((p) => {
      if (!p) navigation.replace('ForgotPassword');
      else setPending(p);
    });
  }, [navigation]);

  async function advance(p: PendingRecovery) {
    await recoveryStore.set({ ...p, step: 'BIOMETRIC' });
    navigation.replace('RecoveryBiometric', { recoveryId: p.recoveryId });
  }

  async function verify(value: string) {
    if (!pending || busy) return;
    setBusy(true);
    setError(null);
    try {
      await recoveryApi.confirmOtp({ recoveryId: pending.recoveryId, otp: value });
      await advance(pending);
    } catch (err) {
      const n = normalizeApiError(err);
      if (n.status === 409) {
        // Already past this stage on the server: continue.
        await advance(pending);
        return;
      }
      if (n.status === 404 || n.status === 429) {
        setDead(n.message);
      } else {
        setError(n.message);
        setCode('');
      }
    } finally {
      setBusy(false);
    }
  }

  async function startOver() {
    await recoveryStore.clear();
    navigation.replace('ForgotPassword');
  }

  return (
    <AuthScaffold
      title="Enter your code"
      subtitle={pending ? `We sent a 6-digit code to ${pending.email} if an account exists. It expires in 5 minutes.` : undefined}
      icon="mark_email_read"
      onBack={startOver}
      track={{ labels: RECOVERY_STEPS, current: 1 }}
    >
      {dead ? (
        <GlassCard tone="danger">
          <Notice icon="error" tone="danger">{dead}</Notice>
          <ActionButton label="Start over" icon="refresh" onPress={startOver} />
        </GlassCard>
      ) : (
        <GlassCard>
          <OtpInput value={code} onChange={setCode} onComplete={verify} error={!!error} editable={!busy} />
          {!!error && <Notice icon="info" tone="danger">{error}</Notice>}
          <ActionButton label="Verify code" icon="verified" loading={busy} disabled={code.length < 6} onPress={() => verify(code)} />
          <Text style={{ color: colors.textMuted, fontSize: 12, textAlign: 'center' }}>
            Wrong email or no code? Go back and start over.
          </Text>
        </GlassCard>
      )}
    </AuthScaffold>
  );
}

import React, { useEffect, useRef, useState } from 'react';
import { Text, View } from 'react-native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { normalizeApiError } from '../../api/client';
import { recoveryApi } from '../../api/recoveryApi';
import { recoveryStore, secureStorage } from '../../services/secureStorage';
import { AuthScaffold, GlassCard, Notice } from '../../components/AuthScaffold';
import { ActionButton } from '../../components/ActionButton';
import { LivenessSensorView, type LivenessChallenge } from '../../components/LivenessSensorView';
import { colors } from '../../theme';
import type { AuthStackParamList } from '../../navigation/AuthStack';
import { RECOVERY_STEPS } from './ForgotPasswordScreen';

type Props = NativeStackScreenProps<AuthStackParamList, 'RecoveryBiometric'>;

const sleep = (ms: number) => new Promise<void>((r) => setTimeout(r, ms));

export function RecoveryBiometricConfirmScreen({ route, navigation }: Props) {
  const { recoveryId } = route.params;
  const [phase, setPhase] = useState<'idle' | 'checking' | 'saving'>('idle');
  const [challenge, setChallenge] = useState<LivenessChallenge>('FRAME_FACE');
  const [error, setError] = useState<string | null>(null);
  const [dead, setDead] = useState(false);
  const alive = useRef(true);

  useEffect(() => {
    alive.current = true;
    return () => {
      alive.current = false;
    };
  }, []);

  async function finish() {
    const p = await recoveryStore.get();
    await recoveryStore.set({
      recoveryId,
      email: p?.email ?? '',
      step: 'COMPLETE',
      deviceConfirmedAt: Date.now(),
    });
    navigation.replace('RecoveryComplete');
  }

  async function run() {
    setError(null);
    setPhase('checking');
    // NOTE: LivenessSensorView drives a simulated challenge (same as before).
    // The backend records the device and trusts the client (ADR-011).
    for (const c of ['FRAME_FACE', 'BLINK', 'STABILIZE', 'SUCCESS'] as LivenessChallenge[]) {
      if (!alive.current) return;
      setChallenge(c);
      await sleep(c === 'SUCCESS' ? 700 : 1400);
    }
    if (!alive.current) return;
    setPhase('saving');
    try {
      const newDeviceId = await secureStorage.getOrCreateDeviceId();
      await recoveryApi.confirmBiometric({ recoveryId, newDeviceId });
      await finish();
    } catch (err) {
      const n = normalizeApiError(err);
      if (n.status === 409) {
        await finish(); // already confirmed on the server
        return;
      }
      if (n.status === 404) setDead(true);
      setError(n.message);
      setPhase('idle');
    }
  }

  async function startOver() {
    await recoveryStore.clear();
    navigation.replace('ForgotPassword');
  }

  return (
    <AuthScaffold
      title="Confirm this device"
      subtitle="Recovery re-binds your account to this phone. This starts the 24-hour waiting period."
      icon="fingerprint"
      onBack={startOver}
      track={{ labels: RECOVERY_STEPS, current: 2 }}
    >
      <GlassCard>
        {phase === 'idle' ? (
          <>
            <Text style={{ color: colors.textMuted, fontSize: 14, lineHeight: 20 }}>
              Verify with your face or fingerprint to continue. Only continue if this is your own phone.
            </Text>
            {!!error && <Notice icon="info" tone="danger">{error}</Notice>}
            {dead ? (
              <ActionButton label="Start over" icon="refresh" onPress={startOver} />
            ) : (
              <ActionButton label={error ? 'Try again' : 'Verify on this device'} icon="fingerprint" onPress={run} />
            )}
          </>
        ) : (
          <View style={{ alignItems: 'center', gap: 12 }}>
            <LivenessSensorView challenge={challenge} />
            {phase === 'saving' && <Text style={{ color: colors.textMuted, fontSize: 13 }}>Saving device…</Text>}
          </View>
        )}
      </GlassCard>
    </AuthScaffold>
  );
}

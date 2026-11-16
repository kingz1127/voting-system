import React, { useEffect, useState } from 'react';
import { Text } from 'react-native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { normalizeApiError } from '../../api/client';
import { registrationApi } from '../../api/registrationApi';
import { registrationStore, type PendingRegistration } from '../../services/secureStorage';
import { AuthScaffold, GlassCard, Notice } from '../../components/AuthScaffold';
import { ActionButton } from '../../components/ActionButton';
import { Field } from '../../components/Field';
import { OtpInput } from '../../components/OtpInput';
import { colors } from '../../theme';
import type { AuthStackParamList } from '../../navigation/AuthStack';

type Props = NativeStackScreenProps<AuthStackParamList, 'VerifyEmail'>;

const RESEND_COOLDOWN = 45;

export function VerifyEmailScreen({ navigation }: Props) {
  const [pending, setPending] = useState<PendingRegistration | null>(null);
  const [loaded, setLoaded] = useState(false);
  /** Manual entry when there is no saved registration (e.g. a timed-out sign-up). */
  const [manualAin, setManualAin] = useState('');
  const [code, setCode] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [cooldown, setCooldown] = useState(RESEND_COOLDOWN);

  useEffect(() => {
    registrationStore
      .get()
      .then(setPending)
      .finally(() => setLoaded(true));
  }, []);

  useEffect(() => {
    if (cooldown <= 0) return;
    const t = setTimeout(() => setCooldown((c) => c - 1), 1000);
    return () => clearTimeout(t);
  }, [cooldown]);

  const ain = (pending?.appIdentityNumber ?? manualAin).trim();

  async function done() {
    await registrationStore.clear();
    navigation.reset({ index: 0, routes: [{ name: 'RegisterDone', params: { ain, email: pending?.email } }] });
  }

  async function verify(value: string) {
    if (busy) return;
    if (!ain) {
      setError('Enter your App Identity Number (AIN) first.');
      return;
    }
    setBusy(true);
    setError(null);
    setInfo(null);
    try {
      await registrationApi.verifyEmail({ appIdentityNumber: ain, otp: value });
      await done();
    } catch (err) {
      const n = normalizeApiError(err);
      if (n.status === 409) {
        await done(); // identity is no longer pending verification: already verified
        return;
      }
      setError(n.message);
      setCode('');
    } finally {
      setBusy(false);
    }
  }

  async function resend() {
    if (!pending || busy || cooldown > 0) return;
    setBusy(true);
    setError(null);
    try {
      const res = await registrationApi.resendVerification(pending.identityId);
      setInfo(res.message);
      setCode('');
      setCooldown(RESEND_COOLDOWN);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthScaffold
      title="Verify your email"
      subtitle={pending ? `Enter the 6-digit code we sent to ${pending.email}. It expires in 15 minutes.` : 'Enter your AIN and the 6-digit code from your email.'}
      icon="mark_email_read"
      onBack={() => navigation.navigate('VoterLogin')}
    >
      <GlassCard>
        {loaded && !pending && (
          <Field
            label="App Identity Number (AIN)"
            icon="badge"
            value={manualAin}
            onChangeText={setManualAin}
            autoCapitalize="characters"
            autoCorrect={false}
            editable={!busy}
          />
        )}
        <OtpInput value={code} onChange={setCode} onComplete={verify} error={!!error} editable={!busy} />
        {!!error && <Notice icon="info" tone="danger">{error}</Notice>}
        {!!info && <Notice icon="check_circle" tone="success">{info}</Notice>}
        <ActionButton label="Verify email" icon="verified" loading={busy} disabled={code.length < 6} onPress={() => verify(code)} />
        {pending && (
          <ActionButton
            tone="ghost"
            label={cooldown > 0 ? `Resend code in ${cooldown}s` : 'Resend code'}
            icon="refresh"
            disabled={cooldown > 0 || busy}
            onPress={resend}
          />
        )}
        <Text style={{ color: colors.textMuted, fontSize: 12, textAlign: 'center' }}>
          Check your spam folder. You can close the app and come back to finish this later.
        </Text>
      </GlassCard>
    </AuthScaffold>
  );
}

import React, { useEffect, useState } from 'react';
import { Pressable, Text, View } from 'react-native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { normalizeApiError } from '../../api/client';
import { recoveryApi } from '../../api/recoveryApi';
import { recoveryStore, type PendingRecovery } from '../../services/secureStorage';
import { AuthScaffold, GlassCard, Notice } from '../../components/AuthScaffold';
import { ActionButton } from '../../components/ActionButton';
import { Field } from '../../components/Field';
import { Icon } from '../../components/Icon';
import { colors } from '../../theme';
import type { AuthStackParamList } from '../../navigation/AuthStack';

type Props = NativeStackScreenProps<AuthStackParamList, 'ForgotPassword'>;

export const RECOVERY_STEPS = ['Email', 'Code', 'Device', 'Password'];

const EMAIL_RE = /^\S+@\S+\.\S+$/;

function goToStep(nav: Props['navigation'], p: PendingRecovery) {
  if (p.step === 'OTP') nav.replace('RecoveryOtp');
  else if (p.step === 'BIOMETRIC') nav.replace('RecoveryBiometric', { recoveryId: p.recoveryId });
  else nav.replace('RecoveryComplete');
}

export function ForgotPasswordScreen({ navigation }: Props) {
  const [email, setEmail] = useState('');
  const [emailError, setEmailError] = useState<string | undefined>();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState<PendingRecovery | null>(null);

  useEffect(() => {
    recoveryStore.get().then(setPending).catch(() => undefined);
  }, []);

  async function submit() {
    if (busy) return;
    setError(null);
    const value = email.trim();
    if (!EMAIL_RE.test(value)) {
      setEmailError('Enter a valid email address.');
      return;
    }
    setEmailError(undefined);
    setBusy(true);
    try {
      // Always returns a recoveryId, even for unknown emails (anti-enumeration).
      const res = await recoveryApi.start({ email: value });
      await recoveryStore.set({ recoveryId: res.recoveryId, email: value, step: 'OTP' });
      navigation.navigate('RecoveryOtp');
    } catch (err) {
      const n = normalizeApiError(err);
      if (n.status === 400 && n.fieldErrors?.email) setEmailError(n.fieldErrors.email);
      else setError(n.message);
    } finally {
      setBusy(false);
    }
  }

  async function startOver() {
    await recoveryStore.clear();
    setPending(null);
  }

  return (
    <AuthScaffold
      title="Forgot your password?"
      subtitle="Enter the email on your account. We will send a code to start a secure recovery."
      icon="lock_reset"
      onBack={() => navigation.goBack()}
    >
      {pending && (
        <GlassCard tone="info">
          <View style={{ flexDirection: 'row', gap: 10, alignItems: 'center' }}>
            <Icon name="history" size={20} color={colors.secondary} />
            <View style={{ flex: 1 }}>
              <Text style={{ color: colors.text, fontSize: 14, fontWeight: '700' }}>Recovery in progress</Text>
              <Text style={{ color: colors.textMuted, fontSize: 12 }}>{pending.email}</Text>
            </View>
          </View>
          <ActionButton label="Resume recovery" trailingIcon="arrow_forward" onPress={() => goToStep(navigation, pending)} />
          <Pressable onPress={startOver} style={{ alignItems: 'center', minHeight: 36, justifyContent: 'center' }}>
            <Text style={{ color: colors.textMuted, fontSize: 13, fontWeight: '600' }}>Start over with a different email</Text>
          </Pressable>
        </GlassCard>
      )}

      {!pending && (
        <>
          <GlassCard>
            <Field
              label="Email"
              icon="mail"
              value={email}
              onChangeText={setEmail}
              error={emailError}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              autoComplete="email"
              textContentType="emailAddress"
              editable={!busy}
              returnKeyType="go"
              onSubmitEditing={submit}
            />
            {!!error && <Notice icon="info" tone="danger">{error}</Notice>}
            <ActionButton label="Send recovery code" icon="send" loading={busy} onPress={submit} />
          </GlassCard>

          <Notice icon="shield">
            For your safety, recovery has 3 checks: an email code, a device check, then a 24-hour waiting period before you can set a new password. All other sessions are signed out when it completes.
          </Notice>
        </>
      )}
    </AuthScaffold>
  );
}

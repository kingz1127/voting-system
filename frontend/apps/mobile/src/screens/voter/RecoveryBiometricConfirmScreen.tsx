import React, { useState } from 'react';
import { View, Text, StyleSheet } from 'react-native';
import Animated, { FadeIn } from 'react-native-reanimated';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { Button } from '../../components/Button';
import { Disclaimer } from '../../components/Disclaimer';
import { LivenessSensorView } from '../../components/LivenessSensorView';
import { colors, radius, spacing, typography } from '../../theme';
import { secureStorage } from '../../services/secureStorage';
import type { AuthStackParamList } from '../../navigation/AuthStack';

type Props = NativeStackScreenProps<AuthStackParamList, 'RecoveryBiometric'>;

export function RecoveryBiometricConfirmScreen({ route, navigation }: Props) {
  const recoveryId = (route.params as any)?.recoveryId ?? 'ACTIVE';

  const [isVerifying, setIsVerifying] = useState(false);
  const [challenge, setChallenge] = useState<'FRAME_FACE' | 'BLINK' | 'STABILIZE' | 'SUCCESS'>('FRAME_FACE');
  const [confirmed, setConfirmed] = useState(false);

  function runBiometricChallenge() {
    setIsVerifying(true);
    setChallenge('FRAME_FACE');

    setTimeout(() => {
      setChallenge('BLINK');
      setTimeout(() => {
        setChallenge('STABILIZE');
        setTimeout(async () => {
          setChallenge('SUCCESS');
          await secureStorage.getOrCreateDeviceId();
          setTimeout(() => {
            setIsVerifying(false);
            setConfirmed(true);
          }, 800);
        }, 1500);
      }, 1500);
    }, 1500);
  }

  return (
    <View style={styles.container}>
      <Animated.View entering={FadeIn.duration(250)} style={styles.content}>
        <Text style={styles.kicker}>Account Recovery · Stage 3</Text>
        <Text style={styles.title}>Confirm Mobile Biometrics</Text>
        <Text style={styles.desc}>
          Recovery ID: <Text style={styles.mono}>{recoveryId.slice(0, 8)}…</Text>
        </Text>

        <Disclaimer compact />

        <View style={styles.card}>
          {confirmed ? (
            <View style={{ gap: spacing[2], alignItems: 'center' }}>
              <Text style={{ fontSize: 44 }}>✓</Text>
              <Text style={styles.successTitle}>Biometric Re-Enrollment Confirmed!</Text>
              <Text style={styles.successDesc}>
                Your device hardware has been successfully re-bound to your account.
                You can now return to the portal to complete your password reset once the statutory cooling-off window finishes.
              </Text>
              <Button label="Return to Sign In" onPress={() => navigation.navigate('VoterLogin')} fullWidth />
            </View>
          ) : isVerifying ? (
            <LivenessSensorView challenge={challenge} />
          ) : (
            <View style={{ gap: spacing[3] }}>
              <Text style={styles.cardText}>
                To protect against fraudulent takeover attempts, account recovery requires biometric confirmation from your mobile device.
              </Text>
              <Button label="Authenticate with Face / Fingerprint" onPress={runBiometricChallenge} fullWidth />
            </View>
          )}
        </View>
      </Animated.View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background, padding: spacing[4], justifyContent: 'center' },
  content: { gap: spacing[3] },
  kicker: { fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', textTransform: 'uppercase' },
  title: { fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text },
  desc: { fontSize: typography.size.sm, color: colors.textMuted },
  mono: { fontFamily: 'monospace', fontWeight: '700', color: colors.text },
  card: { padding: spacing[5], borderRadius: radius.md, borderWidth: 1, borderColor: colors.border, backgroundColor: colors.surfaceRaised },
  cardText: { fontSize: typography.size.sm, color: colors.textMuted, lineHeight: 20 },
  successTitle: { fontSize: typography.size.md, fontWeight: '700', color: colors.success },
  successDesc: { fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center', lineHeight: 18 },
});
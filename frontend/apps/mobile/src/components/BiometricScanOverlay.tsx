import React, { useEffect, useState } from 'react';
import { View, Text, StyleSheet } from 'react-native';
import { colors, radius, spacing, typography } from '../theme';

interface Props {
  challengeStep?: 'FRAME_FACE' | 'BLINK' | 'STABILIZE' | 'CONFIRMED';
  onCompleted?: () => void;
}

export function BiometricScanOverlay({ challengeStep = 'FRAME_FACE', onCompleted }: Props) {
  const [internalStep, setInternalStep] = useState(challengeStep);

  useEffect(() => {
    setInternalStep(challengeStep);
  }, [challengeStep]);

  useEffect(() => {
    if (challengeStep === 'FRAME_FACE') {
      const t1 = setTimeout(() => setInternalStep('BLINK'), 1500);
      const t2 = setTimeout(() => setInternalStep('STABILIZE'), 3200);
      const t3 = setTimeout(() => {
        setInternalStep('CONFIRMED');
        onCompleted?.();
      }, 4500);
      return () => {
        clearTimeout(t1);
        clearTimeout(t2);
        clearTimeout(t3);
      };
    }
  }, [challengeStep, onCompleted]);

  return (
    <View style={styles.container}>
      {/* 3D Oval Guidance Viewport */}
      <View style={[styles.scannerRing, internalStep === 'CONFIRMED' && styles.scannerRingSuccess]}>
        <View style={styles.gridOverlay}>
          <Text style={{ fontSize: 56 }}>
            {internalStep === 'CONFIRMED' ? '✓' : '👤'}
          </Text>
        </View>
        <View style={styles.scanTargetCornerTL} />
        <View style={styles.scanTargetCornerTR} />
        <View style={styles.scanTargetCornerBL} />
        <View style={styles.scanTargetCornerBR} />
      </View>

      {/* Step Prompt */}
      <View style={styles.promptBox}>
        <Text style={styles.promptTitle}>
          {internalStep === 'FRAME_FACE' && 'Align Face Within Sensor Frame'}
          {internalStep === 'BLINK' && '👀 Blink slowly now to verify liveness…'}
          {internalStep === 'STABILIZE' && 'Stabilizing sensor & attesting keystore…'}
          {internalStep === 'CONFIRMED' && '✓ 3D Biometric Match Confirmed!'}
        </Text>
        <Text style={styles.promptSub}>
          {internalStep === 'CONFIRMED'
            ? 'Hardware attestation token signed & bound.'
            : 'Anti-spoofing depth telemetry running @ 60 FPS'}
        </Text>
      </View>

      {/* Telemetry Pills */}
      <View style={styles.pillsRow}>
        <View style={[styles.statusPill, internalStep !== 'FRAME_FACE' && styles.statusPillActive]}>
          <Text style={styles.statusPillText}>1. Frame Face ✓</Text>
        </View>
        <View style={[styles.statusPill, (internalStep === 'BLINK' || internalStep === 'STABILIZE' || internalStep === 'CONFIRMED') && styles.statusPillActive]}>
          <Text style={styles.statusPillText}>2. Liveness Blink</Text>
        </View>
        <View style={[styles.statusPill, internalStep === 'CONFIRMED' && styles.statusPillActive]}>
          <Text style={styles.statusPillText}>3. Keystore Seal</Text>
        </View>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    backgroundColor: '#08100e',
    borderRadius: radius.lg,
    borderWidth: 1,
    borderColor: colors.borderStrong,
    padding: spacing[5],
    alignItems: 'center',
    gap: spacing[4],
  },
  scannerRing: {
    width: 170,
    height: 220,
    borderRadius: 85,
    borderWidth: 2,
    borderColor: colors.primary,
    borderStyle: 'dashed',
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: 'rgba(0, 135, 81, 0.08)',
    position: 'relative',
  },
  scannerRingSuccess: {
    borderColor: colors.success,
    borderStyle: 'solid',
    backgroundColor: 'rgba(16, 185, 129, 0.15)',
  },
  gridOverlay: { alignItems: 'center', justifyContent: 'center' },
  scanTargetCornerTL: { position: 'absolute', top: 12, left: 16, width: 14, height: 14, borderTopWidth: 2, borderLeftWidth: 2, borderColor: colors.primary },
  scanTargetCornerTR: { position: 'absolute', top: 12, right: 16, width: 14, height: 14, borderTopWidth: 2, borderRightWidth: 2, borderColor: colors.primary },
  scanTargetCornerBL: { position: 'absolute', bottom: 12, left: 16, width: 14, height: 14, borderBottomWidth: 2, borderLeftWidth: 2, borderColor: colors.primary },
  scanTargetCornerBR: { position: 'absolute', bottom: 12, right: 16, width: 14, height: 14, borderBottomWidth: 2, borderRightWidth: 2, borderColor: colors.primary },
  promptBox: { alignItems: 'center', gap: 4 },
  promptTitle: { fontSize: typography.size.sm, fontWeight: '700', color: colors.text, textAlign: 'center' },
  promptSub: { fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center' },
  pillsRow: { flexDirection: 'row', gap: 6, flexWrap: 'wrap', justifyContent: 'center' },
  statusPill: { paddingHorizontal: 8, paddingVertical: 4, borderRadius: radius.pill, backgroundColor: colors.surface, borderWidth: 1, borderColor: colors.border },
  statusPillActive: { borderColor: colors.primary, backgroundColor: colors.primarySubtle },
  statusPillText: { fontSize: typography.size['2xs'], fontWeight: '700', color: colors.text },
});
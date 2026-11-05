import React, { useEffect } from 'react';
import { View, Text, StyleSheet } from 'react-native';
import Animated, {
  useSharedValue,
  useAnimatedStyle,
  withRepeat,
  withTiming,
  Easing,
  FadeIn,
  FadeOut,
} from 'react-native-reanimated';
import { colors, radius, typography } from '../theme';

export type LivenessChallenge = 'FRAME_FACE' | 'BLINK' | 'STABILIZE' | 'SUCCESS';

interface Props {
  challenge: LivenessChallenge;
}

export function LivenessSensorView({ challenge }: Props) {
  const pulse = useSharedValue(1);

  useEffect(() => {
    pulse.value = withRepeat(
      withTiming(1.12, { duration: 900, easing: Easing.inOut(Easing.ease) }),
      -1,
      true
    );
  }, []);

  const ringStyle = useAnimatedStyle(() => ({
    transform: [{ scale: pulse.value }],
    opacity: 1.8 - pulse.value,
  }));

  const isSuccess = challenge === 'SUCCESS';

  return (
    <View style={styles.container}>
      {/* Animated Glowing Sensor Ring */}
      <Animated.View style={[styles.pulseRing, ringStyle, isSuccess && styles.ringSuccess]} />

      {/* Target Biometric Oval Guide */}
      <View style={[styles.ovalFrame, isSuccess ? styles.frameSuccess : styles.frameActive]}>
        <Text style={styles.icon}>
          {isSuccess ? '✓' : challenge === 'BLINK' ? '👁️' : challenge === 'STABILIZE' ? '⏳' : '👤'}
        </Text>
      </View>

      {/* Dynamic Instruction Pill */}
      <Animated.View entering={FadeIn.duration(200)} exiting={FadeOut.duration(200)} style={styles.instructionBox}>
        <Text style={styles.instruction}>
          {challenge === 'FRAME_FACE' && 'Center your face within the green frame'}
          {challenge === 'BLINK' && '👀 Blink your eyes slowly…'}
          {challenge === 'STABILIZE' && '✓ Hold steady. Verifying biometric depth…'}
          {challenge === 'SUCCESS' && '✓ 3D Face Verified & Bound to Device'}
        </Text>
      </Animated.View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    alignItems: 'center',
    justifyContent: 'center',
    paddingVertical: 24,
  },
  pulseRing: {
    position: 'absolute',
    width: 200,
    height: 250,
    borderRadius: 100,
    borderWidth: 2,
    borderColor: colors.primary,
  },
  ringSuccess: {
    borderColor: colors.success,
  },
  ovalFrame: {
    width: 170,
    height: 220,
    borderRadius: 85,
    borderWidth: 3.5,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: 'rgba(15, 122, 61, 0.05)',
  },
  frameActive: {
    borderColor: colors.primary,
  },
  frameSuccess: {
    borderColor: colors.success,
    backgroundColor: 'rgba(21, 128, 61, 0.12)',
  },
  icon: {
    fontSize: 44,
  },
  instructionBox: {
    marginTop: 18,
    paddingHorizontal: 16,
    paddingVertical: 8,
    borderRadius: radius.pill,
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
  },
  instruction: {
    fontSize: typography.size.sm,
    fontWeight: '700',
    color: colors.text,
    textAlign: 'center',
  },
});
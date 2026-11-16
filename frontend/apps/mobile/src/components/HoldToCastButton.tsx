import React, { useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Alert, Pressable, Text, Vibration, View } from 'react-native';
import Animated, { Easing, useAnimatedStyle, useSharedValue, withTiming } from 'react-native-reanimated';
import { colors, radius } from '../theme';
import { Icon } from './Icon';

const HOLD_MS = 1500;

/**
 * Deliberate press-and-hold confirmation (prevents accidental votes).
 * Screen-reader users get an "activate" action that asks for confirmation instead.
 * This is a hold gesture, not a biometric check.
 */
export function HoldToCastButton({
  label = 'Hold to Cast Ballot',
  disabled,
  loading,
  onComplete,
}: {
  label?: string;
  disabled?: boolean;
  loading?: boolean;
  onComplete: () => void;
}) {
  const progress = useSharedValue(0);
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const fired = useRef(false);
  const [holding, setHolding] = useState(false);
  const off = disabled || loading;

  useEffect(
    () => () => {
      if (timer.current) clearTimeout(timer.current);
    },
    [],
  );

  const fill = useAnimatedStyle(() => ({ width: `${progress.value * 100}%` }));

  function start() {
    if (off) return;
    fired.current = false;
    setHolding(true);
    progress.value = 0;
    progress.value = withTiming(1, { duration: HOLD_MS, easing: Easing.linear });
    timer.current = setTimeout(() => {
      fired.current = true;
      setHolding(false);
      Vibration.vibrate([0, 40, 60, 40]);
      progress.value = withTiming(0, { duration: 200 });
      onComplete();
    }, HOLD_MS);
  }

  function cancel() {
    if (timer.current) clearTimeout(timer.current);
    timer.current = null;
    if (!fired.current) {
      setHolding(false);
      progress.value = withTiming(0, { duration: 180 });
    }
  }

  function a11yConfirm() {
    if (off) return;
    Alert.alert('Cast your ballot?', 'This cannot be changed after you confirm.', [
      { text: 'Cancel', style: 'cancel' },
      { text: 'Cast ballot', onPress: onComplete },
    ]);
  }

  return (
    <Pressable
      onPressIn={start}
      onPressOut={cancel}
      disabled={off}
      accessibilityRole="button"
      accessibilityLabel={label}
      accessibilityHint="Press and hold for 1.5 seconds to cast your vote"
      accessibilityState={{ disabled: !!off, busy: !!loading }}
      accessibilityActions={[{ name: 'activate', label: 'Cast ballot' }]}
      onAccessibilityAction={(e) => {
        if (e.nativeEvent.actionName === 'activate') a11yConfirm();
      }}
      style={{
        height: 52,
        borderRadius: radius.lg,
        overflow: 'hidden',
        justifyContent: 'center',
        backgroundColor: off ? colors.primaryDisabled : colors.primary,
      }}
    >
      <Animated.View pointerEvents="none" style={[{ position: 'absolute', left: 0, top: 0, bottom: 0, backgroundColor: colors.primaryContainer, opacity: 0.85 }, fill]} />
      <View pointerEvents="none" style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 8 }}>
        {loading ? (
          <ActivityIndicator color={colors.textOnPrimary} />
        ) : (
          <>
            <Icon name="how_to_vote" size={22} color={holding ? colors.textOnContainer : colors.textOnPrimary} />
            <Text style={{ color: holding ? colors.textOnContainer : colors.textOnPrimary, fontSize: 16, fontWeight: '800' }}>
              {holding ? 'Keep holding…' : label}
            </Text>
            <Icon name="lock" size={18} color={holding ? colors.textOnContainer : colors.textOnPrimary} />
          </>
        )}
      </View>
    </Pressable>
  );
}

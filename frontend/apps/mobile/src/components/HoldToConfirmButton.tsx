import React, { useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Alert, Pressable, Text, Vibration, View } from 'react-native';
import Animated, { Easing, useAnimatedStyle, useSharedValue, withTiming } from 'react-native-reanimated';
import { colors, radius } from '../theme';
import { Icon } from './Icon';

/**
 * Press-and-hold to confirm a destructive action (default 3 s). Releasing early cancels.
 * Screen-reader users get an "activate" action that asks a plain yes/no instead.
 */
export function HoldToConfirmButton({
  label,
  holdingLabel = 'Keep holding…',
  icon = 'warning',
  holdMs = 3000,
  disabled,
  loading,
  onComplete,
}: {
  label: string;
  holdingLabel?: string;
  icon?: string;
  holdMs?: number;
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
    progress.value = withTiming(1, { duration: holdMs, easing: Easing.linear });
    timer.current = setTimeout(() => {
      fired.current = true;
      setHolding(false);
      Vibration.vibrate([0, 60, 80, 60]);
      progress.value = withTiming(0, { duration: 200 });
      onComplete();
    }, holdMs);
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
    Alert.alert('Are you sure?', 'This cannot be undone.', [
      { text: 'Cancel', style: 'cancel' },
      { text: 'Yes, do it', style: 'destructive', onPress: onComplete },
    ]);
  }

  return (
    <Pressable
      onPressIn={start}
      onPressOut={cancel}
      disabled={off}
      accessibilityRole="button"
      accessibilityLabel={label}
      accessibilityHint={`Press and hold for ${Math.round(holdMs / 1000)} seconds to confirm`}
      accessibilityState={{ disabled: !!off, busy: !!loading }}
      accessibilityActions={[{ name: 'activate', label }]}
      onAccessibilityAction={(e) => {
        if (e.nativeEvent.actionName === 'activate') a11yConfirm();
      }}
      style={{
        height: 54,
        borderRadius: radius.lg,
        overflow: 'hidden',
        justifyContent: 'center',
        backgroundColor: off ? colors.surfaceHighest : '#93000A',
      }}
    >
      <Animated.View pointerEvents="none" style={[{ position: 'absolute', left: 0, top: 0, bottom: 0, backgroundColor: colors.danger, opacity: 0.55 }, fill]} />
      <View pointerEvents="none" style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 8 }}>
        {loading ? (
          <ActivityIndicator color={colors.textOnContainer} />
        ) : (
          <>
            <Icon name={icon} size={20} color={off ? colors.textDisabled : colors.textOnContainer} />
            <Text style={{ color: off ? colors.textDisabled : colors.textOnContainer, fontSize: 15, fontWeight: '800' }}>
              {holding ? holdingLabel : label}
            </Text>
          </>
        )}
      </View>
    </Pressable>
  );
}

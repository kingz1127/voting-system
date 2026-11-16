import React, { useEffect } from 'react';
import { Text, View } from 'react-native';
import Animated, { Easing, useAnimatedStyle, useReducedMotion, useSharedValue, withRepeat, withTiming } from 'react-native-reanimated';
import type { LiveMode } from '../hooks/useLiveTally';
import { colors } from '../theme';

const META: Record<LiveMode, { label: string; fg: string; bg: string; pulse: boolean }> = {
  live: { label: 'LIVE', fg: colors.primary, bg: colors.successSubtle, pulse: true },
  polling: { label: 'AUTO-REFRESH 5s', fg: colors.tertiary, bg: colors.successSubtle, pulse: true },
  final: { label: 'FINAL', fg: colors.textMuted, bg: colors.surfaceHigh, pulse: false },
  paused: { label: 'NOT STARTED', fg: colors.secondary, bg: colors.warningSubtle, pulse: false },
  offline: { label: 'OFFLINE', fg: colors.danger, bg: colors.dangerSubtle, pulse: false },
};

export function LiveBadge({ mode }: { mode: LiveMode }) {
  const m = META[mode];
  const reduce = useReducedMotion();
  const o = useSharedValue(1);
  useEffect(() => {
    if (!m.pulse || reduce) {
      o.value = 1;
      return;
    }
    o.value = withRepeat(withTiming(0.25, { duration: 900, easing: Easing.inOut(Easing.quad) }), -1, true);
  }, [m.pulse, reduce, o]);
  const dot = useAnimatedStyle(() => ({ opacity: o.value }));
  return (
    <View accessibilityLabel={`Status: ${m.label}`} style={{ flexDirection: 'row', alignItems: 'center', gap: 6, paddingHorizontal: 10, paddingVertical: 4, borderRadius: 999, backgroundColor: m.bg, alignSelf: 'flex-start' }}>
      <Animated.View style={[{ width: 8, height: 8, borderRadius: 4, backgroundColor: m.fg }, dot]} />
      <Text style={{ color: m.fg, fontSize: 11, fontWeight: '800', letterSpacing: 0.8 }}>{m.label}</Text>
    </View>
  );
}

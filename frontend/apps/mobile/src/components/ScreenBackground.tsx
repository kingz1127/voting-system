import React, { memo, useEffect, useMemo } from 'react';
import { Dimensions, StyleSheet, View, type ViewStyle } from 'react-native';
import Animated, {
  Easing,
  useAnimatedStyle,
  useReducedMotion,
  useSharedValue,
  withRepeat,
  withSequence,
  withTiming,
} from 'react-native-reanimated';
import { colors } from '../theme';

const { width: W, height: H } = Dimensions.get('window');

/** Soft glow: stacked translucent circles (no native blur dependency). */
function Orb({
  size,
  color,
  style,
  drift,
  delay = 0,
}: {
  size: number;
  color: string;
  style: ViewStyle;
  drift: number;
  delay?: number;
}) {
  const reduce = useReducedMotion();
  const t = useSharedValue(0);

  useEffect(() => {
    if (reduce) return;
    t.value = withRepeat(
      withSequence(
        withTiming(1, { duration: 7000 + delay, easing: Easing.inOut(Easing.quad) }),
        withTiming(0, { duration: 7000 + delay, easing: Easing.inOut(Easing.quad) }),
      ),
      -1,
    );
  }, [reduce, delay, t]);

  const anim = useAnimatedStyle(() => ({
    transform: [
      { translateX: t.value * drift },
      { translateY: t.value * -drift * 0.6 },
      { scale: 1 + t.value * 0.06 },
    ],
  }));

  const layers = [1, 0.74, 0.5, 0.28];
  return (
    <Animated.View pointerEvents="none" style={[{ position: 'absolute', width: size, height: size }, style, anim]}>
      {layers.map((k, i) => (
        <View
          key={i}
          style={{
            position: 'absolute',
            width: size * k,
            height: size * k,
            borderRadius: size,
            left: (size - size * k) / 2,
            top: (size - size * k) / 2,
            backgroundColor: color,
            opacity: 0.045,
          }}
        />
      ))}
    </Animated.View>
  );
}

/** Faint civic grid (the pattern from the onboarding card). */
const Grid = memo(function Grid() {
  const step = 32;
  const lines = useMemo(() => {
    const v = Array.from({ length: Math.ceil(W / step) }, (_, i) => i * step);
    const h = Array.from({ length: Math.ceil(H / step) }, (_, i) => i * step);
    return { v, h };
  }, []);
  const base = { position: 'absolute' as const, backgroundColor: colors.primary, opacity: 0.06 };
  return (
    <View pointerEvents="none" style={StyleSheet.absoluteFill}>
      {lines.v.map((x) => (
        <View key={`v${x}`} style={[base, { left: x, top: 0, bottom: 0, width: StyleSheet.hairlineWidth }]} />
      ))}
      {lines.h.map((y) => (
        <View key={`h${y}`} style={[base, { top: y, left: 0, right: 0, height: StyleSheet.hairlineWidth }]} />
      ))}
    </View>
  );
});

/** Wrap every screen: <ScreenBackground>{content}</ScreenBackground>. `grid` adds the civic grid. */
export function ScreenBackground({ children, grid = false }: { children: React.ReactNode; grid?: boolean }) {
  return (
    <View style={{ flex: 1, backgroundColor: colors.background }}>
      <View pointerEvents="none" style={StyleSheet.absoluteFill}>
        {grid && <Grid />}
        <Orb size={300} color={colors.primary} style={{ top: -90, left: W / 2 - 150 }} drift={18} />
        <Orb size={230} color={colors.secondary} style={{ top: H * 0.3, right: -90 }} drift={-14} delay={1500} />
        <Orb size={260} color={colors.tertiaryContainer} style={{ top: H * 0.55, left: -100 }} drift={16} delay={3000} />
      </View>
      {children}
    </View>
  );
}

import React from 'react';
import { ActivityIndicator, Pressable, Text, type ViewStyle } from 'react-native';
import Animated, { useAnimatedStyle, useSharedValue, withTiming } from 'react-native-reanimated';
import { colors, radius } from '../theme';
import { Icon } from './Icon';

export function ActionButton({
  label,
  onPress,
  loading,
  disabled,
  icon,
  trailingIcon,
  tone = 'solid',
  style,
}: {
  label: string;
  onPress: () => void;
  loading?: boolean;
  disabled?: boolean;
  icon?: string;
  trailingIcon?: string;
  tone?: 'solid' | 'ghost';
  style?: ViewStyle;
}) {
  const s = useSharedValue(1);
  const anim = useAnimatedStyle(() => ({ transform: [{ scale: s.value }] }));
  const off = disabled || loading;
  const solid = tone === 'solid';
  const fg = solid ? colors.textOnContainer : colors.primary;

  return (
    <Animated.View style={[{ width: '100%' }, anim, style]}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={label}
        accessibilityState={{ disabled: !!off, busy: !!loading }}
        disabled={off}
        onPress={onPress}
        onPressIn={() => {
          s.value = withTiming(0.98, { duration: 90 });
        }}
        onPressOut={() => {
          s.value = withTiming(1, { duration: 120 });
        }}
        style={{
          height: 52,
          borderRadius: radius.lg,
          alignItems: 'center',
          justifyContent: 'center',
          flexDirection: 'row',
          gap: 8,
          backgroundColor: solid ? (off && !loading ? colors.primaryDisabled : colors.primaryContainer) : colors.surfaceHigh,
        }}
      >
        {loading ? (
          <ActivityIndicator color={colors.textOnContainer} />
        ) : (
          <>
            {icon && <Icon name={icon} size={20} color={fg} />}
            <Text style={{ color: solid ? colors.textOnContainer : colors.text, fontSize: 16, fontWeight: '700' }}>{label}</Text>
            {trailingIcon && <Icon name={trailingIcon} size={20} color={fg} />}
          </>
        )}
      </Pressable>
    </Animated.View>
  );
}
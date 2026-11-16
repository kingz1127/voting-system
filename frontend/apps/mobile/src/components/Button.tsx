import React from 'react';
import {
  ActivityIndicator,
  Pressable,
  Text,
  type PressableProps,
  type ViewStyle,
} from 'react-native';
import Animated, {
  useAnimatedStyle,
  useSharedValue,
  withTiming,
  useReducedMotion,
} from 'react-native-reanimated';
import { colors, radius, spacing, typography, minTouchTarget } from '../../src/theme';

type Variant = 'primary' | 'secondary' | 'danger';

interface ButtonProps extends Omit<PressableProps, 'children' | 'style'> {
  label: string;
  variant?: Variant;
  loading?: boolean;
  fullWidth?: boolean;
  style?: ViewStyle;
}

const bg: Record<Variant, string> = {
  primary: colors.primaryContainer,   // #008751 — matches ActionButton + sample HTML
  secondary: colors.surface,
  danger: colors.danger,
};
const fg: Record<Variant, string> = {
  primary: colors.textOnContainer,    // #FDFFF9 — white
  secondary: colors.text,
  danger: colors.textOnPrimary,
};

export function Button({
  label,
  variant = 'primary',
  loading,
  disabled,
  fullWidth,
  style,
  ...rest
}: ButtonProps) {
  const reduce = useReducedMotion();
  const scale = useSharedValue(1);
  const animStyle = useAnimatedStyle(() => ({ transform: [{ scale: scale.value }] }));
  const isDisabled = disabled || loading;

  return (
    <Animated.View style={[animStyle, fullWidth && { width: '100%' }]}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={label}
        accessibilityState={{ disabled: isDisabled, busy: loading }}
        disabled={isDisabled}
        onPressIn={() => {
          if (!reduce && !isDisabled) scale.value = withTiming(0.98, { duration: 100 });
        }}
        onPressOut={() => {
          scale.value = withTiming(1, { duration: 100 });
        }}
        style={[
          {
            minHeight: minTouchTarget,
            paddingHorizontal: spacing[5],
            paddingVertical: spacing[3],
            borderRadius: radius.md,
            backgroundColor: isDisabled ? colors.primaryDisabled : bg[variant],
            borderWidth: variant === 'secondary' ? 1 : 0,
            borderColor: colors.border,
            flexDirection: 'row',
            alignItems: 'center',
            justifyContent: 'center',
            gap: spacing[2],
          },
          style,
        ]}
        {...rest}
      >
        {loading && (
          <ActivityIndicator
            size="small"
            color={fg[variant]}
            accessibilityElementsHidden
            importantForAccessibility="no-hide-descendants"
          />
        )}
        <Text
          style={{
            color: fg[variant],
            fontSize: typography.size.md,
            fontWeight: typography.weight.semibold,
          }}
        >
          {label}
        </Text>
      </Pressable>
    </Animated.View>
  );
}
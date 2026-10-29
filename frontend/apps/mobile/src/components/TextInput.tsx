import React, { useId } from 'react';
import {
  Text,
  TextInput as RNTextInput,
  View,
  type TextInputProps as RNTextInputProps,
} from 'react-native';
import { colors, radius, spacing, typography } from '../../../../src/theme';

interface Props extends RNTextInputProps {
  label: string;
  error?: string;
  hint?: string;
}

export function TextInput({ label, error, hint, style, ...rest }: Props) {
  // React.useId is not available in RN 0.75 without the polyfill; use a
  // simple ref-based id since the field is labelled by visible text.
  const inputRef = React.useRef<RNTextInput>(null);

  return (
    <View style={{ gap: spacing[1] }}>
      <Text
        accessibilityRole="text"
        style={{
          fontSize: typography.size.sm,
          fontWeight: typography.weight.medium,
          color: colors.text,
        }}
        onPress={() => inputRef.current?.focus()}
      >
        {label}
      </Text>
      <RNTextInput
        ref={inputRef}
        accessibilityLabel={label}
        accessibilityHint={hint}
        accessibilityState={{ disabled: rest.editable === false }}
        style={[
          {
            minHeight: 44,
            paddingHorizontal: spacing[3],
            paddingVertical: spacing[2],
            borderRadius: radius.md,
            borderWidth: 1,
            borderColor: error ? colors.danger : colors.border,
            fontSize: typography.size.md,
            color: colors.text,
            backgroundColor: colors.surfaceRaised,
          },
          style,
        ]}
        placeholderTextColor={colors.textDisabled}
        {...rest}
      />
      {hint && !error && (
        <Text style={{ fontSize: typography.size.xs, color: colors.textMuted }}>
          {hint}
        </Text>
      )}
      {error && (
        <Text
          accessibilityRole="alert"
          accessibilityLiveRegion="polite"
          style={{ fontSize: typography.size.xs, color: colors.danger, fontWeight: '500' }}
        >
          {error}
        </Text>
      )}
    </View>
  );
}
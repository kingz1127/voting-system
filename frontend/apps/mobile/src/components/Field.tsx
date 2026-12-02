import React, { useState } from 'react';
import { Pressable, Text, TextInput, View, type TextInputProps } from 'react-native';
import { colors, radius } from '../theme';
import { Icon } from './Icon';

interface Props extends TextInputProps {
  label: string;
  icon?: string;
  error?: string;
  /** Adds an eye toggle (use for passwords). */
  revealable?: boolean;
}

export function Field({ label, icon, error, revealable, secureTextEntry, style, onFocus, onBlur, ...rest }: Props) {
  const [focused, setFocused] = useState(false);
  const [hidden, setHidden] = useState(true);
  const secure = revealable ? hidden : secureTextEntry;

  return (
    <View style={{ gap: 6 }}>
      <Text style={{ color: colors.textMuted, fontSize: 11, fontWeight: '600', letterSpacing: 0.6, textTransform: 'uppercase' }}>
        {label}
      </Text>
      <View
        style={{
          height: 48,
          flexDirection: 'row',
          alignItems: 'center',
          borderRadius: radius.md,
          paddingHorizontal: 12,
          backgroundColor: focused ? colors.surface : colors.surfaceLowest,
          borderWidth: 1,
          borderColor: error ? colors.danger : focused ? colors.primary : 'transparent',
        }}
      >
        {icon && <Icon name={icon} size={20} color={colors.textMuted} style={{ marginRight: 10 }} />}
        <TextInput
          accessibilityLabel={label}
          placeholderTextColor={colors.textDisabled}
          selectionColor={colors.primary}
          secureTextEntry={secure}
          onFocus={(e) => {
            setFocused(true);
            onFocus?.(e);
          }}
          onBlur={(e) => {
            setFocused(false);
            onBlur?.(e);
          }}
          style={[{ flex: 1, color: colors.text, fontSize: 15, paddingVertical: 0 }, style]}
          {...rest}
        />
        {revealable && (
          <Pressable hitSlop={10} onPress={() => setHidden((h) => !h)} accessibilityLabel={hidden ? 'Show password' : 'Hide password'}>
            <Icon name={hidden ? 'visibility' : 'visibility_off'} size={20} color={colors.textMuted} />
          </Pressable>
        )}
      </View>
      {!!error && (
        <Text accessibilityRole="alert" style={{ color: colors.danger, fontSize: 12 }}>
          {error}
        </Text>
      )}
    </View>
  );
}

export default Field;
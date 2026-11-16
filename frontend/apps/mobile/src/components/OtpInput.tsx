import React, { useRef, useState } from 'react';
import { Pressable, Text, TextInput, View } from 'react-native';
import { colors, radius } from '../theme';

/** 6 boxes driven by one hidden numeric input. Calls onComplete when full. */
export function OtpInput({
  value,
  onChange,
  onComplete,
  length = 6,
  error,
  editable = true,
}: {
  value: string;
  onChange: (v: string) => void;
  onComplete?: (v: string) => void;
  length?: number;
  error?: boolean;
  editable?: boolean;
}) {
  const ref = useRef<TextInput>(null);
  const [focused, setFocused] = useState(false);

  function handle(t: string) {
    const digits = t.replace(/\D/g, '').slice(0, length);
    onChange(digits);
    if (digits.length === length) onComplete?.(digits);
  }

  return (
    <Pressable onPress={() => ref.current?.focus()} accessibilityLabel="One-time code">
      <View style={{ flexDirection: 'row', gap: 8, justifyContent: 'space-between' }}>
        {Array.from({ length }).map((_, i) => {
          const ch = value[i];
          const isCurrent = focused && i === Math.min(value.length, length - 1);
          return (
            <View
              key={i}
              style={{
                flex: 1,
                height: 56,
                borderRadius: radius.md,
                alignItems: 'center',
                justifyContent: 'center',
                backgroundColor: colors.surfaceLowest,
                borderWidth: 1.5,
                borderColor: error ? colors.danger : isCurrent ? colors.primary : ch ? colors.border : 'transparent',
              }}
            >
              <Text style={{ color: colors.text, fontSize: 24, fontWeight: '700' }}>{ch ?? ''}</Text>
            </View>
          );
        })}
      </View>
      <TextInput
        ref={ref}
        value={value}
        onChangeText={handle}
        keyboardType="number-pad"
        maxLength={length}
        autoFocus
        editable={editable}
        textContentType="oneTimeCode"
        autoComplete="sms-otp"
        caretHidden
        onFocus={() => setFocused(true)}
        onBlur={() => setFocused(false)}
        style={{ position: 'absolute', top: 0, left: 0, right: 0, bottom: 0, opacity: 0.02, color: 'transparent' }}
      />
    </Pressable>
  );
}

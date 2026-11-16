import React from 'react';
import { Text, View } from 'react-native';
import Animated, { useAnimatedStyle, withTiming } from 'react-native-reanimated';
import { colors } from '../theme';
import { PASSWORD_MIN, passwordScore } from '../utils/password';

const LABELS = ['', 'Too short', 'Okay', 'Good', 'Strong'];
const TONES = ['', colors.danger, colors.secondary, colors.tertiary, colors.primary];

function Bar({ filled, tone }: { filled: boolean; tone: string }) {
  const style = useAnimatedStyle(() => ({ opacity: withTiming(filled ? 1 : 0.25, { duration: 180 }) }));
  return <Animated.View style={[{ flex: 1, height: 4, borderRadius: 2, backgroundColor: filled ? tone : colors.border }, style]} />;
}

export function PasswordStrength({ value }: { value: string }) {
  const score = passwordScore(value);
  return (
    <View style={{ gap: 6 }}>
      <View style={{ flexDirection: 'row', gap: 6 }}>
        {[1, 2, 3, 4].map((n) => (
          <Bar key={n} filled={n <= score} tone={TONES[score] || colors.border} />
        ))}
      </View>
      <View style={{ flexDirection: 'row', justifyContent: 'space-between' }}>
        <Text style={{ color: colors.textMuted, fontSize: 12 }}>{PASSWORD_MIN}+ characters. Mix letters, numbers and symbols.</Text>
        <Text style={{ color: TONES[score] || colors.textMuted, fontSize: 12, fontWeight: '700' }}>{LABELS[score]}</Text>
      </View>
    </View>
  );
}

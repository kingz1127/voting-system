import React from 'react';
import { Text, View } from 'react-native';
import { colors } from '../theme';
import { ActionButton } from './ActionButton';
import { Icon } from './Icon';

export function SectionError({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <View style={{ padding: 14, gap: 10, borderRadius: 14, backgroundColor: colors.dangerSubtle }}>
      <View style={{ flexDirection: 'row', gap: 8 }}>
        <Icon name="error" size={18} color={colors.danger} />
        <Text accessibilityRole="alert" style={{ flex: 1, color: colors.danger, fontSize: 13, lineHeight: 18 }}>{message}</Text>
      </View>
      <ActionButton tone="ghost" label="Try again" icon="refresh" onPress={onRetry} />
    </View>
  );
}

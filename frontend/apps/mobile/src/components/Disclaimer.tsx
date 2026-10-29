import React from 'react';
import { View, Text } from 'react-native';
import { colors, radius, spacing, typography } from '../../../../src/theme';
import { config } from '../constants/config';

export function Disclaimer({ compact = false }: { compact?: boolean }) {
  return (
    <View
      accessibilityRole="text"
      accessibilityLabel={`Disclaimer: ${config.disclaimer}`}
      style={{
        backgroundColor: colors.warningSubtle,
        borderWidth: 1,
        borderColor: colors.warning,
        borderRadius: radius.md,
        padding: compact ? spacing[2] : spacing[3],
      }}
    >
      <Text
        style={{
          fontSize: compact ? typography.size.xs : typography.size.sm,
          lineHeight: compact ? typography.lineHeight.xs : typography.lineHeight.sm,
          color: colors.text,
        }}
      >
        <Text style={{ fontWeight: '700' }}>Not an official election platform. </Text>
        {config.disclaimer}
      </Text>
    </View>
  );
}
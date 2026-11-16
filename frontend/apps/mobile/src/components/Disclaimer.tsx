// import React from 'react';
// import { View, Text } from 'react-native';
// import { colors, radius, spacing, typography } from '../../src/theme';
// import { config } from '../constants/config';
//
// export function Disclaimer({ compact = false }: { compact?: boolean }) {
//   return (
//     <View
//       accessibilityRole="text"
//       accessibilityLabel={`Disclaimer: ${config.disclaimer}`}
//       style={{
//         backgroundColor: colors.warningSubtle,
//         borderWidth: 1,
//         borderColor: colors.warning,
//         borderRadius: radius.md,
//         padding: compact ? spacing[2] : spacing[3],
//       }}
//     >
//       <Text
//         style={{
//           fontSize: compact ? typography.size.xs : typography.size.sm,
//           lineHeight: compact ? typography.lineHeight.xs : typography.lineHeight.sm,
//           color: colors.text,
//         }}
//       >
//         <Text style={{ fontWeight: '700' }}>Not an official election platform. </Text>
//         {config.disclaimer}
//       </Text>
//     </View>
//   );
// }


import React from 'react';
import { View, Text, StyleSheet } from 'react-native';
import { colors, radius, spacing, typography } from '../theme';
import { config } from '../constants/config';

export function Disclaimer({ compact = false }: { compact?: boolean }) {
  const disclaimerText =
    config?.disclaimer ||
    'This is a personal/portfolio project. It is not affiliated with INEC and is not an official election platform.';

  const fontSize = compact
    ? typography?.size?.xs ?? 12
    : typography?.size?.sm ?? 14;

  const lineHeight = compact
    ? typography?.lineHeight?.xs ?? 16
    : typography?.lineHeight?.sm ?? 20;

  return (
    <View
      accessibilityRole="text"
      accessibilityLabel={`Disclaimer: ${disclaimerText}`}
      style={styles.container}
    >
      <Text style={[styles.text, { fontSize, lineHeight }]}>
        <Text style={styles.bold}>Not an official election platform. </Text>
        {disclaimerText}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    backgroundColor: colors.warningSubtle,
    borderWidth: 1,
    borderColor: colors.warning,
    borderRadius: radius.md,
    padding: spacing[3],
  },
  text: {
    color: colors.text,
  },
  bold: {
    fontWeight: '700',
    color: colors.warning,
  },
});
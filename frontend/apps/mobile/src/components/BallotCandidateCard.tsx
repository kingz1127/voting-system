// import React from 'react';
// import { Pressable, Text, View, StyleSheet } from 'react-native';
// import Animated, { useSharedValue, useAnimatedStyle, withSpring } from 'react-native-reanimated';
// import { colors, radius, spacing, typography } from '../theme';
//
// interface Props {
//   name: string;
//   partyName?: string;
//   isSelected: boolean;
//   onSelect: () => void;
// }
//
// export function BallotCandidateCard({ name, partyName, isSelected, onSelect }: Props) {
//   const scale = useSharedValue(1);
//
//   const cardAnim = useAnimatedStyle(() => ({
//     transform: [{ scale: scale.value }],
//   }));
//
//   return (
//     <Animated.View style={cardAnim}>
//       <Pressable
//         accessibilityRole="radio"
//         accessibilityState={{ checked: isSelected }}
//         onPressIn={() => {
//           scale.value = withSpring(0.97, { damping: 15 });
//         }}
//         onPressOut={() => {
//           scale.value = withSpring(1, { damping: 15 });
//         }}
//         onPress={onSelect}
//         style={[
//           styles.card,
//           isSelected ? styles.cardSelected : styles.cardDefault,
//         ]}
//       >
//         <View style={{ flex: 1, gap: 2 }}>
//           <Text style={styles.name}>{name}</Text>
//           {partyName && (
//             <View style={styles.partyBadge}>
//               <Text style={styles.partyText}>{partyName}</Text>
//             </View>
//           )}
//         </View>
//
//         {/* Radio Indicator */}
//         <View style={[styles.radioCircle, isSelected && styles.radioActive]}>
//           {isSelected && <View style={styles.radioInnerDot} />}
//         </View>
//       </Pressable>
//     </Animated.View>
//   );
// }
//
// const styles = StyleSheet.create({
//   card: {
//     minHeight: 64,
//     padding: spacing[4],
//     borderRadius: radius.md,
//     flexDirection: 'row',
//     alignItems: 'center',
//     justifyContent: 'space-between',
//     borderWidth: 1.5,
//   },
//   cardDefault: {
//     borderColor: colors.border,
//     backgroundColor: colors.surfaceRaised,
//   },
//   cardSelected: {
//     borderColor: colors.primary,
//     backgroundColor: colors.primarySubtle,
//     shadowColor: colors.primary,
//     shadowOffset: { width: 0, height: 2 },
//     shadowOpacity: 0.15,
//     shadowRadius: 4,
//     elevation: 3,
//   },
//   name: {
//     fontSize: typography.size.md,
//     fontWeight: '700',
//     color: colors.text,
//   },
//   partyBadge: {
//     alignSelf: 'flex-start',
//     paddingHorizontal: 8,
//     paddingVertical: 2,
//     borderRadius: radius.sm,
//     backgroundColor: 'rgba(15, 122, 61, 0.1)',
//     marginTop: 2,
//   },
//   partyText: {
//     fontSize: typography.size.xs,
//     color: colors.primary,
//     fontWeight: '700',
//   },
//   radioCircle: {
//     width: 24,
//     height: 24,
//     borderRadius: 12,
//     borderWidth: 2,
//     borderColor: colors.borderStrong,
//     alignItems: 'center',
//     justifyContent: 'center',
//   },
//   radioActive: {
//     borderColor: colors.primary,
//   },
//   radioInnerDot: {
//     width: 12,
//     height: 12,
//     borderRadius: 6,
//     backgroundColor: colors.primary,
//   },
// });



import React from 'react';
import { Pressable, Text, View, StyleSheet } from 'react-native';
import Animated, { useSharedValue, useAnimatedStyle, withSpring } from 'react-native-reanimated';
import { colors, radius, spacing, typography } from '../theme';

interface Props {
  name: string;
  partyName?: string;
  isSelected: boolean;
  onSelect: () => void;
  manifesto?: string;
}

export function BallotCandidateCard({ name, partyName, manifesto, isSelected, onSelect }: Props) {
  const scale = useSharedValue(1);
  const cardAnim = useAnimatedStyle(() => ({ transform: [{ scale: scale.value }] }));

  return (
    <Animated.View style={cardAnim}>
      <Pressable
        accessibilityRole="radio"
        accessibilityState={{ checked: isSelected }}
        accessibilityLabel={`${name}${partyName ? `, ${partyName}` : ''}`}
        onPressIn={() => { scale.value = withSpring(0.985, { damping: 15 }); }}
        onPressOut={() => { scale.value = withSpring(1, { damping: 15 }); }}
        onPress={onSelect}
        style={[styles.card, isSelected ? styles.cardSelected : styles.cardDefault]}
      >
        <View style={{ width: 44, height: 44, borderRadius: 22, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center' }}>
          <Text style={{ fontSize: 22 }}>👤</Text>
        </View>

        <View style={{ flex: 1, gap: 4, minWidth: 0 }}>
          <Text style={styles.name} numberOfLines={1}>{name}</Text>
          {partyName && (
            <View style={styles.partyBadge}>
              <Text style={styles.partyText}>{partyName}</Text>
            </View>
          )}
          {manifesto && (
            <Text style={{ fontSize: 11, color: colors.textMuted, marginTop: 2 }} numberOfLines={2}>{manifesto}</Text>
          )}
        </View>

        <View style={[styles.radioCircle, isSelected && styles.radioActive]}>
          {isSelected && <View style={styles.radioInnerDot} />}
        </View>
      </Pressable>
    </Animated.View>
  );
}

const styles = StyleSheet.create({
  card: {
    minHeight: 72,
    padding: spacing[3],
    borderRadius: radius.md,
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing[3],
    borderWidth: 1.5,
  },
  cardDefault: { borderColor: colors.border, backgroundColor: colors.surfaceRaised },
  cardSelected: {
    borderColor: colors.primary,
    backgroundColor: colors.surfaceHigh,
    shadowColor: colors.primary,
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.18,
    shadowRadius: 6,
    elevation: 3,
  },
  name: { fontSize: typography.size.md, fontWeight: '700', color: colors.text },
  partyBadge: {
    alignSelf: 'flex-start',
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: radius.sm,
    backgroundColor: colors.primarySubtle,
  },
  partyText: { fontSize: typography.size.xs, color: colors.primary, fontWeight: '700' },
  radioCircle: {
    width: 22, height: 22, borderRadius: 11, borderWidth: 2,
    borderColor: colors.borderStrong, alignItems: 'center', justifyContent: 'center',
  },
  radioActive: { borderColor: colors.primary },
  radioInnerDot: { width: 10, height: 10, borderRadius: 5, backgroundColor: colors.primary },
});
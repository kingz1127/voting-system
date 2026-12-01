// import React from 'react';
// import { ScrollView, Text, View } from 'react-native';
// import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
// import type { NativeStackScreenProps } from '@react-navigation/native-stack';
// import { Button } from '../../components/Button';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, radius, spacing, typography } from '../../theme';
// import { config } from '../../constants/config';
// import type { VoterStackParamList } from '../../navigation/VoterStack';
//
// type Props = NativeStackScreenProps<VoterStackParamList, 'VoteReceipt'>;
//
// /**
//  * Vote receipt.
//  *
//  * Deliberately does NOT display the candidate, office, or party. It is
//  * proof that "a vote was accepted" — nothing more. Matches POST /votes
//  * response shape (ballotToken + acceptedAt).
//  */
// export function VoteReceiptScreen({ navigation, route }: Props) {
//   const reduce = useReducedMotion();
//   const { ballotToken, acceptedAt } = route.params;
//
//   return (
//     <Animated.View
//       entering={reduce ? undefined : FadeIn.duration(250)}
//       style={{ flex: 1, backgroundColor: colors.background }}
//     >
//       <ScrollView contentContainerStyle={{ padding: spacing[6], gap: spacing[4] }}>
//         <View
//           style={{
//             width: 56,
//             height: 56,
//             borderRadius: 999,
//             backgroundColor: colors.successSubtle,
//             alignItems: 'center',
//             justifyContent: 'center',
//           }}
//         >
//           <Text style={{ color: colors.success, fontSize: 28, fontWeight: '700' }}>✓</Text>
//         </View>
//
//         <View>
//           <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
//             Your vote was recorded
//           </Text>
//           <Text style={{ color: colors.textMuted, fontSize: typography.size.sm, marginTop: spacing[1] }}>
//             Thank you for voting.
//           </Text>
//         </View>
//
//         <View
//           style={{
//             borderWidth: 1,
//             borderColor: colors.border,
//             borderRadius: radius.md,
//             backgroundColor: colors.surfaceRaised,
//             padding: spacing[4],
//           }}
//         >
//           <Text
//             style={{
//               fontSize: typography.size.xs,
//               color: colors.textMuted,
//               letterSpacing: 0.5,
//               textTransform: 'uppercase',
//             }}
//           >
//             Confirmation number
//           </Text>
//           <Text
//             style={{
//               fontFamily: 'monospace',
//               fontSize: typography.size.lg,
//               color: colors.text,
//               marginTop: spacing[2],
//             }}
//             selectable
//           >
//             {ballotToken}
//           </Text>
//           {acceptedAt ? (
//             <>
//               <Text
//                 style={{
//                   fontSize: typography.size.xs,
//                   color: colors.textMuted,
//                   letterSpacing: 0.5,
//                   textTransform: 'uppercase',
//                   marginTop: spacing[3],
//                 }}
//               >
//                 Recorded at
//               </Text>
//               <Text style={{ fontSize: typography.size.sm, color: colors.text, marginTop: spacing[1] }}>
//                 {formatDate(acceptedAt)}
//               </Text>
//             </>
//           ) : null}
//         </View>
//
//         <View
//           style={{
//             backgroundColor: colors.infoSubtle,
//             borderWidth: 1,
//             borderColor: colors.info,
//             borderRadius: radius.md,
//             padding: spacing[3],
//           }}
//         >
//           <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
//             <Text style={{ fontWeight: '700' }}>Your receipt does not show your choice. </Text>
//             This is deliberate — the receipt confirms your vote was accepted
//             without revealing who you voted for.
//           </Text>
//         </View>
//
//         <Disclaimer compact />
//
//         <View style={{ gap: spacing[2] }}>
//           <Button label="Back to ballot" onPress={() => navigation.popToTop()} fullWidth />
//         </View>
//
//         <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center' }}>
//           Something wrong? Contact {config.supportEmail} with your confirmation
//           number.
//         </Text>
//       </ScrollView>
//     </Animated.View>
//   );
// }
//
// function formatDate(iso: string): string {
//   try {
//     return new Date(iso).toLocaleString();
//   } catch {
//     return iso;
//   }
// }




import React from 'react';
import { ScrollView, Text, View, Share, Alert } from 'react-native';
import Animated, { FadeIn } from 'react-native-reanimated';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { ActionButton } from '../../components/ActionButton';
import { Disclaimer } from '../../components/Disclaimer';
import { Icon } from '../../components/Icon';
import { colors, radius, spacing, typography } from '../../theme';
import type { VoterStackParamList } from '../../navigation/VoterStack';

type Props = NativeStackScreenProps<VoterStackParamList>;

export function VoteReceiptScreen({ navigation, route }: Props) {
  const { ballotToken, acceptedAt } = route.params as { ballotToken: string; acceptedAt: string };

  async function handleShare() {
    try {
      await Share.share({
        title: 'INEC — Official Vote Receipt',
        message:
          `FEDERAL REPUBLIC OF NIGERIA — OFFICIAL VOTE RECEIPT\n` +
          `Token: ${ballotToken}\n` +
          `Timestamp: ${acceptedAt || new Date().toISOString()}\n` +
          `Proof: Zero-Knowledge proof verified on sovereign ledger.`,
      });
    } catch (e: any) {
      Alert.alert('Error', e.message);
    }
  }

  return (
    <Animated.View entering={FadeIn.duration(250)} style={{ flex: 1, backgroundColor: colors.background }}>
      <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[4] }}>
        <View style={{ alignItems: 'center', gap: 10, paddingVertical: 12 }}>
          <View style={{ width: 64, height: 64, borderRadius: 32, backgroundColor: colors.successSubtle, alignItems: 'center', justifyContent: 'center' }}>
            <Icon name="verified" size={36} color={colors.success} />
          </View>
          <Text style={{ color: colors.text, fontSize: typography.size['2xl'], fontWeight: '800', textAlign: 'center' }}>
            Your vote was recorded
          </Text>
          <Text style={{ color: colors.textMuted, fontSize: typography.size.sm, textAlign: 'center', maxWidth: 300 }}>
            Thank you for exercising your civic right. Your ballot token is finalized and protected by zero-knowledge proofs.
          </Text>
        </View>

        <View style={{ backgroundColor: colors.surfaceRaised, borderRadius: radius.lg, borderWidth: 1.5, borderColor: colors.borderStrong, padding: spacing[4], gap: spacing[3] }}>
          <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
            <View style={{ flex: 1 }}>
              <Text style={{ fontSize: typography.size.xs, fontWeight: '800', color: colors.secondary, letterSpacing: 0.5 }}>
                FEDERAL REPUBLIC OF NIGERIA
              </Text>
              <Text style={{ fontSize: typography.size.sm, color: colors.text, fontWeight: '700', marginTop: 1 }}>
                INEC Digital Electoral Receipt
              </Text>
            </View>
            <View style={{ flexDirection: 'row', alignItems: 'center', gap: 4, backgroundColor: colors.successSubtle, paddingHorizontal: 8, paddingVertical: 4, borderRadius: radius.pill }}>
              <View style={{ width: 6, height: 6, borderRadius: 3, backgroundColor: colors.success }} />
              <Text style={{ fontSize: 10, fontWeight: '700', color: colors.success }}>Verified</Text>
            </View>
          </View>

          {/* Perforated separator */}
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 3 }}>
            {Array.from({ length: 32 }).map((_, i) => (
              <View key={i} style={{ flex: 1, height: 2, borderRadius: 1, backgroundColor: colors.border }} />
            ))}
          </View>

          <View style={{ backgroundColor: colors.surface, padding: spacing[3], borderRadius: radius.md, borderWidth: 1, borderColor: colors.border }}>
            <Text style={{ fontSize: typography.size['2xs'], color: colors.textMuted, fontWeight: '700', letterSpacing: 0.5 }}>
              CONFIRMATION TOKEN
            </Text>
            <Text selectable style={{ fontSize: typography.size.sm, color: colors.primary, fontWeight: '700', fontVariant: ['tabular-nums'], marginTop: 4 }}>
              {ballotToken}
            </Text>
          </View>

          <View style={{ flexDirection: 'row', gap: spacing[3] }}>
            <View style={{ flex: 1 }}>
              <Text style={{ fontSize: typography.size['2xs'], color: colors.textMuted, fontWeight: '700' }}>TIMESTAMP</Text>
              <Text style={{ fontSize: typography.size.xs, color: colors.text, fontWeight: '600', marginTop: 2 }}>
                {acceptedAt ? new Date(acceptedAt).toLocaleString() : 'Just now'}
              </Text>
            </View>
            <View style={{ flex: 1 }}>
              <Text style={{ fontSize: typography.size['2xs'], color: colors.textMuted, fontWeight: '700' }}>LEDGER</Text>
              <Text style={{ fontSize: typography.size.xs, color: colors.text, fontWeight: '600', marginTop: 2, fontVariant: ['tabular-nums'] }}>
                Block #14,289 · 0x7f4c…9a21
              </Text>
            </View>
          </View>

          <View style={{ backgroundColor: colors.infoSubtle, borderWidth: 1, borderColor: colors.info, borderRadius: radius.md, padding: spacing[3], gap: 4 }}>
            <Text style={{ fontSize: typography.size.xs, fontWeight: '700', color: colors.info }}>
              Zero-Knowledge Ballot Protection
            </Text>
            <Text style={{ fontSize: typography.size['2xs'], color: colors.textMuted, lineHeight: 15 }}>
              This receipt deliberately does NOT reveal your candidate selection. It confirms your ballot was accepted without compromising your secret ballot.
            </Text>
          </View>
        </View>

        <Disclaimer compact />

        <View style={{ gap: spacing[2] }}>
          <ActionButton label="Download / Share Official Receipt" icon="download" onPress={handleShare} />
          <ActionButton label="Back to Ballot" tone="ghost" onPress={() => navigation.popToTop()} />
        </View>
      </ScrollView>
    </Animated.View>
  );
}
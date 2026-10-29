import React from 'react';
import { ScrollView, Text, View } from 'react-native';
import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { Button } from '../../components/Button';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';
import type { VoterStackParamList } from '../../navigation/VoterStack';

type Props = NativeStackScreenProps<VoterStackParamList, 'VoteReceipt'>;

/**
 * Vote receipt.
 *
 * Deliberately does NOT display the candidate, office, or party. It is
 * proof that "a vote was accepted" — nothing more. Matches POST /votes
 * response shape (ballotToken + acceptedAt).
 */
export function VoteReceiptScreen({ navigation, route }: Props) {
  const reduce = useReducedMotion();
  const { ballotToken, acceptedAt } = route.params;

  return (
    <Animated.View
      entering={reduce ? undefined : FadeIn.duration(250)}
      style={{ flex: 1, backgroundColor: colors.background }}
    >
      <ScrollView contentContainerStyle={{ padding: spacing[6], gap: spacing[4] }}>
        <View
          style={{
            width: 56,
            height: 56,
            borderRadius: 999,
            backgroundColor: colors.successSubtle,
            alignItems: 'center',
            justifyContent: 'center',
          }}
        >
          <Text style={{ color: colors.success, fontSize: 28, fontWeight: '700' }}>✓</Text>
        </View>

        <View>
          <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
            Your vote was recorded
          </Text>
          <Text style={{ color: colors.textMuted, fontSize: typography.size.sm, marginTop: spacing[1] }}>
            Thank you for voting.
          </Text>
        </View>

        <View
          style={{
            borderWidth: 1,
            borderColor: colors.border,
            borderRadius: radius.md,
            backgroundColor: colors.surfaceRaised,
            padding: spacing[4],
          }}
        >
          <Text
            style={{
              fontSize: typography.size.xs,
              color: colors.textMuted,
              letterSpacing: 0.5,
              textTransform: 'uppercase',
            }}
          >
            Confirmation number
          </Text>
          <Text
            style={{
              fontFamily: 'monospace',
              fontSize: typography.size.lg,
              color: colors.text,
              marginTop: spacing[2],
            }}
            selectable
          >
            {ballotToken}
          </Text>
          {acceptedAt ? (
            <>
              <Text
                style={{
                  fontSize: typography.size.xs,
                  color: colors.textMuted,
                  letterSpacing: 0.5,
                  textTransform: 'uppercase',
                  marginTop: spacing[3],
                }}
              >
                Recorded at
              </Text>
              <Text style={{ fontSize: typography.size.sm, color: colors.text, marginTop: spacing[1] }}>
                {formatDate(acceptedAt)}
              </Text>
            </>
          ) : null}
        </View>

        <View
          style={{
            backgroundColor: colors.infoSubtle,
            borderWidth: 1,
            borderColor: colors.info,
            borderRadius: radius.md,
            padding: spacing[3],
          }}
        >
          <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
            <Text style={{ fontWeight: '700' }}>Your receipt does not show your choice. </Text>
            This is deliberate — the receipt confirms your vote was accepted
            without revealing who you voted for.
          </Text>
        </View>

        <Disclaimer compact />

        <View style={{ gap: spacing[2] }}>
          <Button label="Back to ballot" onPress={() => navigation.popToTop()} fullWidth />
        </View>

        <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center' }}>
          Something wrong? Contact {config.supportEmail} with your confirmation
          number.
        </Text>
      </ScrollView>
    </Animated.View>
  );
}

function formatDate(iso: string): string {
  try {
    return new Date(iso).toLocaleString();
  } catch {
    return iso;
  }
}
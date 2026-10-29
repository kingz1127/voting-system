import React, { useMemo, useState } from 'react';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  Text,
  View,
} from 'react-native';
import { useMutation, useQuery } from '@tanstack/react-query';
import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import type { CastVoteRequest, CastVoteResponse } from '@nv/shared';
import { ballotApi } from '../../api/ballotApi';
import { voteApi } from '../../api/voteApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';
import type { VoterStackParamList } from '../../navigation/VoterStack';

type Props = NativeStackScreenProps<VoterStackParamList, 'VoteConfirm'>;

/**
 * Vote confirmation.
 *
 *  - Requires explicit confirm; does not auto-submit.
 *  - Fresh clientIdempotencyKey per submit (not per render).
 *  - No auto-retry on network failure — see uncertainty view.
 *  - Irreversibility warning is prominent.
 */
export function VoteConfirmScreen({ navigation, route }: Props) {
  const reduce = useReducedMotion();
  const { officeId, candidateId, cycleId } = route.params;

  const ballotQuery = useQuery({
    queryKey: ['ballot', cycleId],
    queryFn: () => ballotApi.myBallot(cycleId),
    staleTime: 10_000,
  });

  const office = useMemo(
    () => ballotQuery.data?.offices.find((o) => o.officeId === officeId),
    [ballotQuery.data, officeId],
  );
  const candidate = useMemo(
    () => office?.candidates.find((c) => c.id === candidateId),
    [office, candidateId],
  );

  const [confirmed, setConfirmed] = useState(false);
  const [uncertain, setUncertain] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const mutation = useMutation<CastVoteResponse, unknown, CastVoteRequest>({
    mutationFn: voteApi.castVote,
    onSuccess: (data) => {
      navigation.replace('VoteReceipt', {
        ballotToken: data.ballotToken,
        acceptedAt: data.acceptedAt,
      });
    },
    onError: (err) => {
      const norm = normalizeApiError(err);
      if (norm.status === 0) {
        // Network uncertainty — do not retry, do not pretend success.
        setUncertain(true);
        return;
      }
      setSubmitError(norm.message);
    },
  });

  function onSubmit() {
    if (!confirmed || mutation.isPending) return;
    setSubmitError(null);
    setUncertain(false);
    mutation.mutate({
      electionCycleId: cycleId,
      officeId,
      candidateId,
      // Fresh per submit action; not per retry.
      clientIdempotencyKey: randomUuid(),
    });
  }

  if (ballotQuery.isPending) {
    return (
      <View style={{ flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.background }}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  if (ballotQuery.isError) {
    const norm = normalizeApiError(ballotQuery.error);
    return (
      <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background }}>
        <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
          Couldn't load ballot details
        </Text>
        <Text style={{ color: colors.danger }}>{norm.message}</Text>
        <Button label="Back to ballot" variant="secondary" onPress={() => navigation.goBack()} />
      </View>
    );
  }

  if (!office || !candidate) {
    return (
      <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background }}>
        <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
          Candidate not found
        </Text>
        <Text style={{ color: colors.textMuted }}>
          This candidate is no longer on your ballot. Reload your ballot to see
          current options.
        </Text>
        <Button label="Back to ballot" onPress={() => navigation.goBack()} />
      </View>
    );
  }

  // ---- Uncertain outcome -----------------------------------------------
  if (uncertain) {
    return (
      <ScrollView
        contentContainerStyle={{ padding: spacing[6], gap: spacing[4], backgroundColor: colors.background }}
      >
        <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
          We couldn't confirm your vote
        </Text>
        <View
          accessibilityRole="alert"
          style={{
            backgroundColor: colors.warningSubtle,
            borderWidth: 1,
            borderColor: colors.warning,
            borderRadius: radius.md,
            padding: spacing[4],
            gap: spacing[2],
          }}
        >
          <Text style={{ fontWeight: '700', color: colors.text }}>
            Your connection dropped before we heard back from the server.
          </Text>
          <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
            <Text style={{ fontWeight: '700' }}>Do not submit again automatically.</Text>{' '}
            Your vote may have been recorded. Returning to your ballot will
            show whether this office has already accepted your vote.
          </Text>
          <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
            If the ballot still shows "not voted" and you want to try again,
            you may. If it shows "voted", you are done. If unsure, contact{' '}
            {config.supportEmail} — do not keep retrying.
          </Text>
        </View>
        <Button label="Return to ballot" onPress={() => navigation.popToTop()} />
      </ScrollView>
    );
  }

  // ---- Confirm ---------------------------------------------------------
  return (
    <Animated.View
      entering={reduce ? undefined : FadeIn.duration(200)}
      style={{ flex: 1, backgroundColor: colors.background }}
    >
      <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[4] }}>
        <View>
          <Text
            style={{
              fontSize: typography.size.xs,
              color: colors.primary,
              fontWeight: '700',
              letterSpacing: 0.5,
              textTransform: 'uppercase',
            }}
          >
            Confirm your vote
          </Text>
          <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text, marginTop: spacing[1] }}>
            {officeTitle(office.officeType)} — {office.jurisdictionValue}
          </Text>
        </View>

        <Disclaimer compact />

        <View
          style={{
            borderWidth: 1,
            borderColor: colors.border,
            borderRadius: radius.md,
            backgroundColor: colors.surfaceRaised,
            padding: spacing[5],
          }}
        >
          <Text style={{ fontSize: typography.size.sm, color: colors.textMuted }}>
            You are about to vote for
          </Text>
          <Text style={{ fontSize: typography.size.xl, fontWeight: '700', color: colors.text, marginTop: spacing[2] }}>
            {candidate.name}
          </Text>
          {candidate.partyName && (
            <Text style={{ color: colors.textMuted, marginTop: spacing[1] }}>
              {candidate.partyName}
            </Text>
          )}
        </View>

        <View
          style={{
            backgroundColor: colors.warningSubtle,
            borderWidth: 1,
            borderColor: colors.warning,
            borderRadius: radius.md,
            padding: spacing[3],
          }}
        >
          <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
            <Text style={{ fontWeight: '700' }}>This cannot be undone. </Text>
            Once submitted, your vote for this office is final. Your choice will
            not be shown on your receipt.
          </Text>
        </View>

        <Pressable
          accessibilityRole="checkbox"
          accessibilityState={{ checked: confirmed }}
          accessibilityLabel="I understand my vote is final and cannot be changed"
          onPress={() => setConfirmed((v) => !v)}
          disabled={mutation.isPending}
          style={{
            flexDirection: 'row',
            alignItems: 'flex-start',
            gap: spacing[2],
            minHeight: 44,
            paddingVertical: spacing[2],
          }}
        >
          <View
            style={{
              width: 22,
              height: 22,
              borderRadius: radius.sm,
              borderWidth: 2,
              borderColor: confirmed ? colors.primary : colors.borderStrong,
              backgroundColor: confirmed ? colors.primary : 'transparent',
              alignItems: 'center',
              justifyContent: 'center',
              marginTop: 2,
            }}
          >
            {confirmed && (
              <Text style={{ color: colors.textOnPrimary, fontWeight: '700', fontSize: 14 }}>✓</Text>
            )}
          </View>
          <Text style={{ flex: 1, fontSize: typography.size.sm, color: colors.text }}>
            I understand that my vote for{' '}
            <Text style={{ fontWeight: '700' }}>{officeTitle(office.officeType)}</Text> is
            final and cannot be changed.
          </Text>
        </Pressable>

        {submitError && (
          <View
            accessibilityRole="alert"
            style={{
              backgroundColor: colors.dangerSubtle,
              borderWidth: 1,
              borderColor: colors.danger,
              borderRadius: radius.md,
              padding: spacing[3],
            }}
          >
            <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>{submitError}</Text>
          </View>
        )}

        <View style={{ gap: spacing[2] }}>
          <Button
            label={mutation.isPending ? 'Submitting…' : 'Submit my vote'}
            onPress={onSubmit}
            loading={mutation.isPending}
            disabled={!confirmed || mutation.isPending}
            fullWidth
          />
          <Button
            label="Cancel"
            variant="secondary"
            onPress={() => navigation.goBack()}
            disabled={mutation.isPending}
            fullWidth
          />
        </View>
      </ScrollView>
    </Animated.View>
  );
}

function officeTitle(type: string): string {
  switch (type) {
    case 'PRESIDENT': return 'President';
    case 'GOVERNOR': return 'Governor';
    case 'SENATOR': return 'Senator';
    case 'HOUSE_OF_REPS': return 'House of Representatives';
    case 'CHAIRMAN': return 'Chairman';
    case 'COUNCILLOR': return 'Councillor';
    default: return type;
  }
}

function randomUuid(): string {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}
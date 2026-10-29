import React from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  RefreshControl,
  Text,
  View,
} from 'react-native';
import { useQuery } from '@tanstack/react-query';
import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import type { BallotOffice, ElectionCycle } from '@nv/shared';
import { electionApi } from '../../api/electionApi';
import { ballotApi } from '../../api/ballotApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';
import type { VoterStackParamList } from '../../navigation/VoterStack';

type Props = NativeStackScreenProps<VoterStackParamList, 'Ballot'>;

/**
 * Ballot screen.
 *
 * Two-step query:
 *   1. GET /elections → first cycle with status ACTIVE
 *   2. GET /ballot/me?electionCycleId=<id> → offices + candidates
 *
 * Known backend state (api-reference.md): candidate list may be empty
 * because candidate-service integration is deferred. Per-office empty
 * state is honest — not a blank page, not fake candidates.
 */
export function BallotScreen({ navigation }: Props) {
  const reduce = useReducedMotion();

  const cycleQuery = useQuery({
    queryKey: ['elections', 'active'],
    queryFn: async (): Promise<ElectionCycle | null> => {
      const cycles = await electionApi.listCycles();
      return cycles.find((c) => c.status === 'ACTIVE') ?? null;
    },
    staleTime: 30_000,
  });

  const ballotQuery = useQuery({
    queryKey: ['ballot', cycleQuery.data?.id],
    queryFn: () => ballotApi.myBallot(cycleQuery.data!.id),
    enabled: !!cycleQuery.data?.id,
    staleTime: 10_000,
  });

  // ---- Guards ----------------------------------------------------------
  if (cycleQuery.isPending) {
    return <CenteredMessage message="Loading active election…" />;
  }

  if (cycleQuery.isError) {
    return (
      <ErrorView
        title="Couldn't load election"
        error={cycleQuery.error}
        onRetry={() => cycleQuery.refetch()}
      />
    );
  }

  if (cycleQuery.data === null) {
    return (
      <NoActiveElection onRefresh={() => cycleQuery.refetch()} />
    );
  }

  if (ballotQuery.isPending) {
    return <CenteredMessage message="Loading your ballot…" />;
  }

  if (ballotQuery.isError) {
    return (
      <ErrorView
        title="Couldn't load your ballot"
        error={ballotQuery.error}
        onRetry={() => ballotQuery.refetch()}
      />
    );
  }

  const ballot = ballotQuery.data;
  const cycle = cycleQuery.data;

  return (
    <Animated.View
      entering={reduce ? undefined : FadeIn.duration(250)}
      style={{ flex: 1, backgroundColor: colors.background }}
    >
      <FlatList
        data={ballot.offices}
        keyExtractor={(o) => o.officeId}
        contentContainerStyle={{ padding: spacing[4], gap: spacing[4] }}
        ListHeaderComponent={
          <View style={{ gap: spacing[3], marginBottom: spacing[2] }}>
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
                {cycle.year} election · Active
              </Text>
              <Text
                style={{
                  fontSize: typography.size['2xl'],
                  fontWeight: '700',
                  color: colors.text,
                  marginTop: spacing[1],
                }}
              >
                Your ballot
              </Text>
              <Text
                style={{
                  fontSize: typography.size.sm,
                  color: colors.textMuted,
                  marginTop: spacing[1],
                }}
              >
                You can vote once per office. Only races in your registered
                jurisdiction are shown.
              </Text>
            </View>
            <Disclaimer compact />
          </View>
        }
        renderItem={({ item }) => (
          <OfficeCard office={item} cycleId={cycle.id} onSelect={navigation.navigate} />
        )}
        ListEmptyComponent={<EmptyBallot />}
        refreshControl={
          <RefreshControl
            refreshing={ballotQuery.isFetching}
            onRefresh={() => ballotQuery.refetch()}
          />
        }
      />
    </Animated.View>
  );
}

function OfficeCard({
  office,
  cycleId,
  onSelect,
}: {
  office: BallotOffice;
  cycleId: string;
  onSelect: (screen: 'VoteConfirm', params: { officeId: string; candidateId: string; cycleId: string }) => void;
}) {
  const hasCandidates = office.candidates.length > 0;

  return (
    <View
      style={{
        borderWidth: 1,
        borderColor: colors.border,
        borderRadius: radius.md,
        backgroundColor: colors.surfaceRaised,
        overflow: 'hidden',
      }}
    >
      <View
        style={{
          padding: spacing[3],
          backgroundColor: colors.surface,
          borderBottomWidth: 1,
          borderBottomColor: colors.border,
          flexDirection: 'row',
          justifyContent: 'space-between',
          alignItems: 'center',
        }}
      >
        <View style={{ flex: 1 }}>
          <Text style={{ fontSize: typography.size.lg, fontWeight: '700', color: colors.text }}>
            {officeTitle(office.officeType)} — {office.jurisdictionValue}
          </Text>
          <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, marginTop: spacing[1] }}>
            {office.candidates.length} candidate{office.candidates.length === 1 ? '' : 's'}
          </Text>
        </View>
        {office.hasVoted && (
          <View
            accessibilityLabel="You have already voted for this office"
            style={{
              paddingHorizontal: spacing[3],
              paddingVertical: 4,
              borderRadius: radius.pill,
              backgroundColor: colors.successSubtle,
            }}
          >
            <Text style={{ color: colors.success, fontSize: typography.size.xs, fontWeight: '700' }}>
              ✓ Voted
            </Text>
          </View>
        )}
      </View>

      <View style={{ padding: spacing[3], gap: spacing[2] }}>
        {!hasCandidates ? (
          <View
            accessibilityRole="text"
            style={{
              padding: spacing[3],
              backgroundColor: colors.warningSubtle,
              borderWidth: 1,
              borderColor: colors.warning,
              borderRadius: radius.sm,
            }}
          >
            <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
              <Text style={{ fontWeight: '700' }}>No approved candidates yet. </Text>
              The backend has not published candidates for this office. This is
              a known limitation — candidates appear once approved.
            </Text>
          </View>
        ) : office.hasVoted ? (
          <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
            Your vote for this office has been recorded. The backend does not
            reveal your choice.
          </Text>
        ) : (
          office.candidates.map((c) => (
            <Pressable
              key={c.id}
              accessibilityRole="button"
              accessibilityLabel={`Select ${c.name}${c.partyName ? `, ${c.partyName}` : ''}`}
              onPress={() =>
                onSelect('VoteConfirm', {
                  officeId: office.officeId,
                  candidateId: c.id,
                  cycleId,
                })
              }
              style={({ pressed }) => ({
                borderWidth: 1,
                borderColor: colors.border,
                borderRadius: radius.sm,
                padding: spacing[3],
                flexDirection: 'row',
                justifyContent: 'space-between',
                alignItems: 'center',
                backgroundColor: pressed ? colors.surface : colors.surfaceRaised,
                minHeight: 44,
              })}
            >
              <View style={{ flex: 1 }}>
                <Text style={{ fontWeight: '700', color: colors.text }}>{c.name}</Text>
                {c.partyName && (
                  <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, marginTop: 2 }}>
                    {c.partyName}
                  </Text>
                )}
              </View>
              <Text style={{ color: colors.primary, fontWeight: '700', marginLeft: spacing[2] }}>
                Select →
              </Text>
            </Pressable>
          ))
        )}
      </View>
    </View>
  );
}

function EmptyBallot() {
  return (
    <View
      style={{
        marginTop: spacing[4],
        padding: spacing[6],
        backgroundColor: colors.surface,
        borderRadius: radius.md,
        alignItems: 'center',
      }}
    >
      <Text style={{ fontWeight: '700', color: colors.text, fontSize: typography.size.md }}>
        No offices in your jurisdiction
      </Text>
      <Text
        style={{
          color: colors.textMuted,
          fontSize: typography.size.sm,
          textAlign: 'center',
          marginTop: spacing[1],
        }}
      >
        There are no races open for your registered state, LGA, or ward in this
        election cycle. Contact {config.supportEmail} if this looks wrong.
      </Text>
    </View>
  );
}

function NoActiveElection({ onRefresh }: { onRefresh: () => void }) {
  return (
    <View style={{ flex: 1, padding: spacing[6], gap: spacing[4], backgroundColor: colors.background }}>
      <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
        No active election
      </Text>
      <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
        There is no election open for voting right now. Check back later.
      </Text>
      <Button label="Refresh" onPress={onRefresh} />
    </View>
  );
}

function CenteredMessage({ message }: { message: string }) {
  return (
    <View
      accessibilityLabel={message}
      accessibilityRole="text"
      style={{ flex: 1, alignItems: 'center', justifyContent: 'center', padding: spacing[6], backgroundColor: colors.background }}
    >
      <ActivityIndicator size="large" color={colors.primary} />
      <Text style={{ marginTop: spacing[3], color: colors.textMuted }}>{message}</Text>
    </View>
  );
}

function ErrorView({
  title,
  error,
  onRetry,
}: {
  title: string;
  error: unknown;
  onRetry: () => void;
}) {
  const norm = normalizeApiError(error);
  return (
    <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background }}>
      <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
        {title}
      </Text>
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
        <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>{norm.message}</Text>
        {norm.correlationId && (
          <Text style={{ color: colors.danger, fontSize: typography.size.xs, marginTop: spacing[1] }}>
            Reference: {norm.correlationId}
          </Text>
        )}
      </View>
      <Button label="Try again" onPress={onRetry} />
    </View>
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
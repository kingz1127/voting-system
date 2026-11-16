import React from 'react';
import { RefreshControl, ScrollView, Text, View } from 'react-native';
import Animated, { FadeInDown, useReducedMotion } from 'react-native-reanimated';
import { Notice } from '../../../components/AuthScaffold';
import { ActionButton } from '../../../components/ActionButton';
import { Icon } from '../../../components/Icon';
import { Skeleton } from '../../../components/Skeleton';
import { stateLabel } from '../../../constants/nigeria';
import type { useVoterHub } from '../../../hooks/useVoterHub';
import { colors } from '../../../theme';
import { firstName, formatDateTime } from '../../../utils/format';
import { ContestList } from './ContestList';
import { ElectionCountdown } from './ElectionCountdown';
import { TurnoutTiles } from './TurnoutTiles';
import { VoterCard } from './VoterCard';

type Hub = ReturnType<typeof useVoterHub>;

function greeting(): string {
  const h = new Date().getHours();
  return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening';
}

function SectionError({ message, onRetry }: { message: string; onRetry: () => void }) {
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

function Heading({ children, right }: { children: string; right?: string }) {
  return (
    <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'baseline', marginTop: 4 }}>
      <Text style={{ color: colors.text, fontSize: 17, fontWeight: '700' }}>{children}</Text>
      {!!right && <Text style={{ color: colors.textMuted, fontSize: 12, fontWeight: '600' }}>{right}</Text>}
    </View>
  );
}

export function VoterHubScreen({ hub, onGoToBallot, onGoToResults }: { hub: Hub; onGoToBallot: () => void; onGoToResults: () => void }) {
  const reduce = useReducedMotion();
  const { profile, cycle, ballot, turnout } = hub;
  const me = profile.data;
  const approved = me?.verificationStatus === 'APPROVED';
  const cyc = cycle.data;

  const offices = ballot.data?.offices ?? [];
  const votedCount = offices.filter((o) => o.hasVoted).length;

  function cta() {
    if (!cyc || offices.length === 0) return null;
    if (votedCount === offices.length) {
      return (
        <>
          <Notice icon="check_circle" tone="success">You have voted in all {offices.length} contests. Thank you for taking part.</Notice>
          <ActionButton label="View live results" icon="analytics" onPress={onGoToResults} />
        </>
      );
    }
    if (cyc.status === 'ACTIVE') return <ActionButton label="Proceed to Official Ballot" icon="how_to_vote" trailingIcon="arrow_forward" onPress={onGoToBallot} />;
    if (cyc.status === 'SCHEDULED') return <ActionButton label={`Voting opens ${formatDateTime(cyc.startDateTime)}`} icon="schedule" disabled onPress={() => undefined} />;
    return <ActionButton tone="ghost" label="Voting closed. View results" icon="analytics" onPress={onGoToResults} />;
  }

  return (
    <ScrollView
      showsVerticalScrollIndicator={false}
      contentContainerStyle={{ padding: 16, paddingBottom: 32, gap: 14 }}
      refreshControl={<RefreshControl refreshing={hub.refreshing} onRefresh={hub.reload} tintColor={colors.primary} colors={[colors.primary]} progressBackgroundColor={colors.surfaceHigh} />}
    >
      {/* Greeting */}
      <View style={{ gap: 4 }}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 6 }}>
          <View style={{ width: 8, height: 8, borderRadius: 4, backgroundColor: approved ? colors.primary : colors.secondary }} />
          <Text style={{ color: approved ? colors.primary : colors.secondary, fontSize: 11, fontWeight: '800', letterSpacing: 1 }}>
            {me ? (approved ? 'ACCREDITED VOTER' : me.verificationStatus === 'REJECTED' ? 'APPLICATION REJECTED' : 'UNDER REVIEW') : 'VOTER PORTAL'}
          </Text>
        </View>
        {me ? (
          <>
            <Text style={{ color: colors.text, fontSize: 22, fontWeight: '700' }}>{greeting()}, {firstName(me.fullName)}</Text>
            <View style={{ flexDirection: 'row', alignItems: 'center', gap: 4 }}>
              <Icon name="location_on" size={15} color={colors.primary} />
              <Text style={{ color: colors.textMuted, fontSize: 13 }}>{stateLabel(me.registeredState)} · {me.registeredLga} · {me.registeredWard}</Text>
            </View>
          </>
        ) : (
          <Text style={{ color: colors.text, fontSize: 22, fontWeight: '700' }}>{greeting()}</Text>
        )}
      </View>

      {/* Profile / card */}
      {profile.status === 'loading' && !me && <Skeleton height={230} radius={16} />}
      {profile.status === 'error' && (
        <SectionError
          message={profile.httpStatus === 404 ? 'No voter profile found for your account. Finish registering to see your card.' : (profile.error ?? 'Could not load your profile.')}
          onRetry={hub.retry}
        />
      )}
      {me && (
        <Animated.View entering={reduce ? undefined : FadeInDown.duration(300)} style={{ gap: 14 }}>
          {me.verificationStatus === 'PENDING_VERIFICATION' && (
            <Notice icon="hourglass_top">Your application is under review. Your Voter ID is emailed once a support officer approves it, and your contests unlock then.</Notice>
          )}
          {me.verificationStatus === 'REJECTED' && (
            <Notice icon="error" tone="danger">{`Your application was rejected: ${me.rejectionReason ?? 'no reason given'}.`}</Notice>
          )}
          <VoterCard profile={me} />
        </Animated.View>
      )}

      {/* Election cycle */}
      {cycle.status === 'loading' && !cyc && <Skeleton height={170} radius={16} />}
      {cycle.status === 'error' && <SectionError message={cycle.error ?? 'Could not load the election.'} onRetry={hub.retry} />}
      {cycle.status === 'ready' && !cyc && <Notice icon="event_busy">No election has been scheduled yet.</Notice>}
      {cyc && <ElectionCountdown cycle={cyc} />}

      {/* Contests */}
      {approved && cyc && (
        <>
          <Heading right={offices.length ? `${votedCount} of ${offices.length} voted` : undefined}>Your contests</Heading>
          {ballot.status === 'loading' && offices.length === 0 && (
            <View style={{ gap: 6 }}>
              <Skeleton height={56} radius={10} />
              <Skeleton height={56} radius={10} />
            </View>
          )}
          {ballot.status === 'error' && <SectionError message={ballot.error ?? 'Could not load your contests.'} onRetry={hub.retry} />}
          {ballot.status === 'ready' && offices.length === 0 && <Notice icon="info">No contests are assigned to your area for this election yet.</Notice>}
          {offices.length > 0 && (
            <>
              <View style={{ height: 6, borderRadius: 3, backgroundColor: colors.surfaceHighest, overflow: 'hidden' }}>
                <View style={{ width: `${(votedCount / offices.length) * 100}%`, height: '100%', backgroundColor: colors.secondary, borderRadius: 3 }} />
              </View>
              <ContestList offices={offices} />
            </>
          )}
          {cta()}
        </>
      )}

      {/* Turnout */}
      {turnout.status === 'loading' && !turnout.data && <Skeleton height={110} radius={14} />}
      {turnout.data && (
        <>
          <Heading>Turnout in your area</Heading>
          <TurnoutTiles stats={turnout.data} />
        </>
      )}
      {turnout.status === 'error' && <SectionError message={turnout.error ?? 'Could not load turnout.'} onRetry={hub.retry} />}
    </ScrollView>
  );
}

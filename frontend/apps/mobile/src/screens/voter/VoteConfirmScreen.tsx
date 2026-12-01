

import React, { useMemo, useState } from 'react';
import { Pressable, ScrollView, Text, View, StyleSheet } from 'react-native';
import { useMutation, useQuery } from '@tanstack/react-query';
import Animated, { FadeIn } from 'react-native-reanimated';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import type { CastVoteRequest, CastVoteResponse } from '@nv/shared';
import { ballotApi } from '../../api/ballotApi';
import { voteApi } from '../../api/voteApi';
import { normalizeApiError } from '../../api/client';
import { ActionButton } from '../../components/ActionButton';
import { Disclaimer } from '../../components/Disclaimer';
import { BiometricScanOverlay } from '../../components/BiometricScanOverlay';
import { PartyBadge } from '../../components/PartyBadge';
import { Icon } from '../../components/Icon';
import { Notice } from '../../components/AuthScaffold';
import { colors, radius, spacing, typography } from '../../theme';
import type { VoterStackParamList } from '../../navigation/VoterStack';

type Props = NativeStackScreenProps<VoterStackParamList>;

export function VoteConfirmScreen({ navigation, route }: Props) {
  const p = (route?.params ?? {}) as any;
  const officeId = p.officeId ?? '';
  const candidateId = p.candidateId ?? '';
  const cycleId = p.cycleId ?? '';
  const fallbackName = p.candidateName ?? 'Accredited Candidate';
  const fallbackParty = p.partyName ?? 'Independent';

  const ballotQuery = useQuery({
    queryKey: ['ballot', cycleId],
    queryFn: () => ballotApi.myBallot(cycleId),
    enabled: !!cycleId,
    staleTime: 10_000,
  });

  const office = useMemo(() => {
    if (!ballotQuery.data?.offices) return null;
    return ballotQuery.data.offices.find((o: any) => o.officeId === officeId || o.id === officeId) ?? null;
  }, [ballotQuery.data, officeId]);

  const candidate = useMemo(() => {
    if (!office?.candidates) return null;
    return office.candidates.find((c: any) => c.id === candidateId || c.candidateId === candidateId) ?? null;
  }, [office, candidateId]);

  const name = candidate?.name ?? fallbackName;
  const party = candidate?.partyName ?? fallbackParty;
  const officeTitle = office?.officeType ?? 'Accredited Office';
  const jurisdiction = office?.jurisdictionValue ?? 'Federal Republic of Nigeria';

  const [confirmed, setConfirmed] = useState(false);
  const [biometricOpen, setBiometricOpen] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const mutation = useMutation<CastVoteResponse, unknown, CastVoteRequest>({
    mutationFn: voteApi.castVote,
    onSuccess: (data) => {
      setBiometricOpen(false);
      (navigation as any).replace('VoteReceipt', {
        ballotToken: data?.ballotToken ?? `TKN-${Date.now().toString(16).toUpperCase()}`,
        acceptedAt: data?.acceptedAt ?? new Date().toISOString(),
      });
    },
    onError: (err) => {
      setBiometricOpen(false);
      const n = normalizeApiError(err);
      setSubmitError(n?.message || 'Error communicating with INEC ballot node.');
    },
  });

  function dispatchVote() {
    const idempotency = 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
      const r = (Math.random() * 16) | 0;
      return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16);
    });
    mutation.mutate({ electionCycleId: cycleId, officeId, candidateId, clientIdempotencyKey: idempotency });
  }

  return (
    <Animated.View entering={FadeIn.duration(200)} style={{ flex: 1, backgroundColor: colors.background }}>
      <ScrollView contentContainerStyle={styles.container}>
        <View>
          <Text style={styles.kicker}>STEP 2 OF 3 · BIOMETRIC BALLOT AUTHORIZATION</Text>
          <Text style={styles.title}>{officeTitle} — {jurisdiction}</Text>
        </View>

        <Disclaimer compact />

        <View style={styles.candidateCard}>
          <View style={styles.avatar}>
            <Text style={{ fontSize: 30 }}>👤</Text>
          </View>
          <View style={{ flex: 1, gap: 4 }}>
            <Text style={styles.candidateName}>{name}</Text>
            <PartyBadge party={party} />
            <Text style={styles.hashText}>
              Ref: #NGA-{officeTitle.slice(0, 4)}-{candidateId.slice(0, 6) || 'OFFIC'}
            </Text>
          </View>
        </View>

        <View style={styles.warningBox}>
          <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
            <Text style={styles.warningTitle}>LEGAL NOTICE · IRREVERSIBLE</Text>
            <View style={styles.statuteBadge}>
              <Text style={styles.statuteText}>Electoral Act §47</Text>
            </View>
          </View>
          <Text style={styles.warningDesc}>
            Nigerian Electoral Law mandates strict single-ballot finality. Once sealed with biometric liveness, your ballot is committed directly to the sovereign ledger and cannot be altered or re-cast.
          </Text>
        </View>

        <Pressable onPress={() => setConfirmed((v) => !v)} style={styles.checkboxRow} accessibilityRole="checkbox" accessibilityState={{ checked: confirmed }}>
          <View style={[styles.checkbox, confirmed && styles.checkboxChecked]}>
            {confirmed && <Icon name="check" size={14} color={colors.textOnContainer} />}
          </View>
          <Text style={styles.checkboxLabel}>
            I confirm my single vote for this race and authorize sovereign biometric liveness verification via this device hardware keystore.
          </Text>
        </Pressable>

        {!!submitError && <Notice icon="info" tone="danger">{submitError}</Notice>}

        <View style={{ gap: spacing[2], marginTop: spacing[2] }}>
          <ActionButton
            label={mutation.isPending ? 'Cryptographically Sealing…' : 'Authorize with 3D Face ID & Cast Ballot'}
            icon="fingerprint"
            disabled={!confirmed || mutation.isPending}
            loading={mutation.isPending}
            onPress={() => { setSubmitError(null); setBiometricOpen(true); }}
          />
          <Pressable
            onPress={() => navigation.goBack()}
            disabled={mutation.isPending}
            accessibilityRole="button"
            style={{ minHeight: 44, alignItems: 'center', justifyContent: 'center' }}
          >
            <Text style={{ color: colors.textMuted, fontSize: typography.size.sm, fontWeight: '600' }}>
              Return to Candidate Selection
            </Text>
          </Pressable>
        </View>
      </ScrollView>

      {/* Biometric challenge modal — reuses your existing overlay */}
      {biometricOpen && (
        <View style={styles.modalBackdrop}>
          <View style={styles.modalCard}>
            <Text style={styles.modalTitle}>Voter Biometric Verification</Text>
            <Text style={styles.modalSubtitle}>Anti-spoofing depth telemetry · 60 FPS</Text>
            <BiometricScanOverlay
              challengeStep="FRAME_FACE"
              onCompleted={dispatchVote}
            />
            {mutation.isPending && (
              <Text style={{ color: colors.primary, fontSize: 12, fontWeight: '700', textAlign: 'center' }}>
                Broadcasting to consensus node…
              </Text>
            )}
          </View>
        </View>
      )}
    </Animated.View>
  );
}

const styles = StyleSheet.create({
  container: { padding: spacing[4], gap: spacing[4], backgroundColor: colors.background },
  kicker: { fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5 },
  title: { fontSize: typography.size['2xl'], fontWeight: '800', color: colors.text, marginTop: 2 },
  candidateCard: {
    backgroundColor: colors.surfaceRaised, borderWidth: 1, borderColor: colors.border,
    borderRadius: radius.lg, padding: spacing[4], flexDirection: 'row', gap: spacing[3], alignItems: 'center',
  },
  avatar: { width: 56, height: 56, borderRadius: 28, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center', borderWidth: 1, borderColor: colors.border },
  candidateName: { fontSize: typography.size.lg, fontWeight: '700', color: colors.text },
  hashText: { fontSize: typography.size.xs, color: colors.textMuted, fontVariant: ['tabular-nums'], marginTop: 2 },
  warningBox: { backgroundColor: colors.warningSubtle, borderWidth: 1, borderColor: colors.warning, borderRadius: radius.md, padding: spacing[3], gap: 6 },
  warningTitle: { fontSize: typography.size.xs, fontWeight: '800', color: colors.warning, letterSpacing: 0.4 },
  statuteBadge: { backgroundColor: colors.warning, paddingHorizontal: 6, paddingVertical: 2, borderRadius: radius.sm },
  statuteText: { fontSize: 10, fontWeight: '800', color: '#000000' },
  warningDesc: { fontSize: typography.size.xs, color: colors.text, lineHeight: 17 },
  checkboxRow: { flexDirection: 'row', gap: spacing[3], alignItems: 'flex-start', paddingVertical: spacing[1] },
  checkbox: { width: 22, height: 22, borderRadius: 4, borderWidth: 2, borderColor: colors.borderStrong, alignItems: 'center', justifyContent: 'center', marginTop: 2 },
  checkboxChecked: { backgroundColor: colors.primaryContainer, borderColor: colors.primaryContainer },
  checkboxLabel: { flex: 1, fontSize: typography.size.sm, color: colors.text, lineHeight: 18 },
  modalBackdrop: { ...StyleSheet.absoluteFillObject, backgroundColor: 'rgba(0,0,0,0.85)', justifyContent: 'center', alignItems: 'center', padding: spacing[4] },
  modalCard: { width: '100%', maxWidth: 340, backgroundColor: colors.surfaceLowest, borderWidth: 1, borderColor: colors.borderEmerald ?? colors.borderStrong, borderRadius: radius.xl, padding: spacing[5], alignItems: 'center', gap: spacing[3] },
  modalTitle: { fontSize: 16, fontWeight: '700', color: colors.text },
  modalSubtitle: { fontSize: 11, color: colors.textMuted, marginBottom: 4 },
});
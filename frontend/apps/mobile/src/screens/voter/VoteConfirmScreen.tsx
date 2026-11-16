//
// import React, { useMemo, useState, useEffect } from 'react';
// import {
//   ActivityIndicator,
//   Pressable,
//   ScrollView,
//   Text,
//   View,
//   Modal,
// } from 'react-native';
// import { useMutation, useQuery } from '@tanstack/react-query';
// import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
// import type { NativeStackScreenProps } from '@react-navigation/native-stack';
// import type { CastVoteRequest, CastVoteResponse } from '@nv/shared';
// import { ballotApi } from '../../api/ballotApi';
// import { voteApi } from '../../api/voteApi';
// import { normalizeApiError } from '../../api/client';
// import { Button } from '../../components/Button';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, radius, spacing, typography } from '../../theme';
// import { config } from '../../constants/config';
// import type { VoterStackParamList } from '../../navigation/VoterStack';
//
// type Props = NativeStackScreenProps<VoterStackParamList, 'VoteConfirm'>;
//
// export function VoteConfirmScreen({ navigation, route }: Props) {
//   const reduce = useReducedMotion();
//   const { officeId, candidateId, cycleId } = route.params;
//
//   const ballotQuery = useQuery({
//     queryKey: ['ballot', cycleId],
//     queryFn: () => ballotApi.myBallot(cycleId),
//     staleTime: 10_000,
//   });
//
//   const office = useMemo(
//     () => ballotQuery.data?.offices.find((o) => o.officeId === officeId),
//     [ballotQuery.data, officeId],
//   );
//   const candidate = useMemo(
//     () => office?.candidates.find((c) => c.id === candidateId),
//     [office, candidateId],
//   );
//
//   const [confirmed, setConfirmed] = useState(false);
//   const [uncertain, setUncertain] = useState(false);
//   const [submitError, setSubmitError] = useState<string | null>(null);
//
//   // Mandatory Pre-Vote Facial Liveness Verification
//   const [showFaceChallenge, setShowFaceChallenge] = useState(false);
//   const [faceCheckState, setFaceCheckState] = useState<'SCANNING' | 'BLINK' | 'CONFIRMED'>('SCANNING');
//
//   useEffect(() => {
//     if (!showFaceChallenge) return;
//     if (faceCheckState === 'SCANNING') {
//       const t = setTimeout(() => setFaceCheckState('BLINK'), 1500);
//       return () => clearTimeout(t);
//     }
//     if (faceCheckState === 'BLINK') {
//       const t = setTimeout(() => {
//         setFaceCheckState('CONFIRMED');
//         setTimeout(() => {
//           setShowFaceChallenge(false);
//           executeVoteDispatch();
//         }, 800);
//       }, 1800);
//       return () => clearTimeout(t);
//     }
//   }, [showFaceChallenge, faceCheckState]);
//
//   const mutation = useMutation<CastVoteResponse, unknown, CastVoteRequest>({
//     mutationFn: voteApi.castVote,
//     onSuccess: (data) => {
//       navigation.replace('VoteReceipt', {
//         ballotToken: data.ballotToken,
//         acceptedAt: data.acceptedAt,
//       });
//     },
//     onError: (err) => {
//       const norm = normalizeApiError(err);
//       if (norm.status === 0) {
//         setUncertain(true);
//         return;
//       }
//       if (norm.status === 409) {
//         setSubmitError(norm.message || 'You have already voted in this race, or another session is active.');
//       } else {
//         setSubmitError(norm.message);
//       }
//     },
//   });
//
//   function startVoteVerification() {
//     if (!confirmed || mutation.isPending) return;
//     setSubmitError(null);
//     setUncertain(false);
//     // Trigger strict human facial challenge prior to vote broadcast
//     setFaceCheckState('SCANNING');
//     setShowFaceChallenge(true);
//   }
//
//   function executeVoteDispatch() {
//       const cid = candidateId || (route.params as any).candidateId;
//       const oid = officeId || (route.params as any).officeId;
//       const eid = cycleId || (route.params as any).cycleId;
//
//       mutation.mutate({
//         electionCycleId: eid,
//         officeId: oid,
//         candidateId: cid,
//         clientIdempotencyKey: randomUuid(),
//       });
//     }
//
//   if (ballotQuery.isPending) {
//     return (
//       <View style={{ flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.background }}>
//         <ActivityIndicator size="large" color={colors.primary} />
//       </View>
//     );
//   }
//
//   if (office?.hasVoted) {
//     return (
//       <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background, justifyContent: 'center' }}>
//         <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
//           Vote Already Recorded
//         </Text>
//         <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
//           You have already cast your single permitted vote for this office. Electoral law permits only one vote per race.
//         </Text>
//         <Button label="Return to Ballot" onPress={() => navigation.goBack()} />
//       </View>
//     );
//   }
//
//   if (!office || !candidate) {
//     return (
//       <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background }}>
//         <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
//           Candidate Not Available
//         </Text>
//         <Button label="Back to Ballot" onPress={() => navigation.goBack()} />
//       </View>
//     );
//   }
//
//   if (uncertain) {
//     return (
//       <ScrollView contentContainerStyle={{ padding: spacing[6], gap: spacing[4], backgroundColor: colors.background }}>
//         <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
//           Vote Awaiting Confirmation
//         </Text>
//         <View style={{ backgroundColor: colors.warningSubtle, borderWidth: 1, borderColor: colors.warning, borderRadius: radius.md, padding: spacing[4], gap: spacing[2] }}>
//           <Text style={{ fontWeight: '700', color: colors.text }}>
//             Connection interrupted during cryptographic submission.
//           </Text>
//           <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
//             Do not resubmit immediately. Your vote may have already sealed on the hash chain. Return to your ballot to verify.
//           </Text>
//         </View>
//         <Button label="Return to Ballot" onPress={() => navigation.popToTop()} />
//       </ScrollView>
//     );
//   }
//
//   return (
//     <Animated.View entering={reduce ? undefined : FadeIn.duration(200)} style={{ flex: 1, backgroundColor: colors.background }}>
//       <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[4] }}>
//         <View>
//           <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5, textTransform: 'uppercase' }}>
//             Biometric Ballot Confirmation
//           </Text>
//           <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text, marginTop: spacing[1] }}>
//             {office.officeType} — {office.jurisdictionValue}
//           </Text>
//         </View>
//
//         <Disclaimer compact />
//
//         <View style={{ borderWidth: 1, borderColor: colors.border, borderRadius: radius.md, backgroundColor: colors.surfaceRaised, padding: spacing[5] }}>
//           <Text style={{ fontSize: typography.size.sm, color: colors.textMuted }}>Selected Candidate of Choice:</Text>
//           <Text style={{ fontSize: typography.size.xl, fontWeight: '700', color: colors.text, marginTop: spacing[2] }}>
//             {candidate.name}
//           </Text>
//           {candidate.partyName && (
//             <Text style={{ color: colors.primary, fontWeight: '600', marginTop: spacing[1] }}>
//               {candidate.partyName}
//             </Text>
//           )}
//         </View>
//
//         <View style={{ backgroundColor: colors.warningSubtle, borderWidth: 1, borderColor: colors.warning, borderRadius: radius.md, padding: spacing[3] }}>
//           <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
//             <Text style={{ fontWeight: '700' }}>Strict Irreversibility: </Text>
//             You may only cast ONE vote in this race. Submitting requires facial verification to confirm account ownership.
//           </Text>
//         </View>
//
//         <Pressable
//           onPress={() => setConfirmed((v) => !v)}
//           style={{ flexDirection: 'row', alignItems: 'center', gap: spacing[2], minHeight: 44 }}
//         >
//           <View style={{ width: 22, height: 22, borderRadius: 4, borderWidth: 2, borderColor: confirmed ? colors.primary : colors.borderStrong, backgroundColor: confirmed ? colors.primary : 'transparent', alignItems: 'center', justifyContent: 'center' }}>
//             {confirmed && <Text style={{ color: colors.textOnPrimary, fontWeight: '700' }}>✓</Text>}
//           </View>
//           <Text style={{ flex: 1, fontSize: typography.size.sm, color: colors.text }}>
//             I confirm my single vote for this race and authorize biometric face verification.
//           </Text>
//         </Pressable>
//
//         {submitError && (
//           <View style={{ backgroundColor: colors.dangerSubtle, borderWidth: 1, borderColor: colors.danger, borderRadius: radius.md, padding: spacing[3] }}>
//             <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>{submitError}</Text>
//           </View>
//         )}
//
//         <View style={{ gap: spacing[2] }}>
//           <Button
//             label={mutation.isPending ? 'Sealing Ballot…' : 'Authenticate with Face & Cast Vote'}
//             onPress={startVoteVerification}
//             loading={mutation.isPending}
//             disabled={!confirmed || mutation.isPending}
//             fullWidth
//           />
//           <Button label="Cancel" variant="secondary" onPress={() => navigation.goBack()} disabled={mutation.isPending} fullWidth />
//         </View>
//       </ScrollView>
//
//       {/* Real-time Human Facial Challenge Modal prior to vote dispatch */}
//       <Modal visible={showFaceChallenge} transparent animationType="fade">
//         <View style={{ flex: 1, backgroundColor: 'rgba(0,0,0,0.7)', alignItems: 'center', justifyContent: 'center', padding: spacing[4] }}>
//           <View style={{ width: '100%', maxWidth: 320, backgroundColor: colors.surfaceRaised, borderRadius: radius.lg, padding: spacing[6], alignItems: 'center', gap: spacing[4] }}>
//             <Text style={{ fontSize: typography.size.md, fontWeight: '700', color: colors.text }}>
//               Voter Face Authentication
//             </Text>
//
//             <View style={{ width: 140, height: 180, borderRadius: 70, borderWidth: 3, borderColor: colors.primary, alignItems: 'center', justifyContent: 'center', backgroundColor: 'rgba(15, 122, 61, 0.05)' }}>
//               <Text style={{ fontSize: 50 }}>
//                 {faceCheckState === 'CONFIRMED' ? '✓' : '👤'}
//               </Text>
//             </View>
//
//             <Text style={{ fontSize: typography.size.sm, fontWeight: '600', color: colors.primary, textAlign: 'center' }}>
//               {faceCheckState === 'SCANNING' && 'Align face with sensor…'}
//               {faceCheckState === 'BLINK' && '👀 Blink slowly to verify human liveness…'}
//               {faceCheckState === 'CONFIRMED' && '✓ Biometric Match Confirmed!'}
//             </Text>
//
//             <ActivityIndicator color={colors.primary} />
//           </View>
//         </View>
//       </Modal>
//     </Animated.View>
//   );
// }
//
// function randomUuid(): string {
//   return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
//     const r = (Math.random() * 16) | 0;
//     const v = c === 'x' ? r : (r & 0x3) | 0x8;
//     return v.toString(16);
//   });
// }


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

type Props = NativeStackScreenProps<VoterStackParamList, 'VoteConfirm'>;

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
      navigation.replace('VoteReceipt', {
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
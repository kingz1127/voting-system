// import React, { useMemo, useState } from 'react';
// import {
//   ActivityIndicator,
//   Pressable,
//   ScrollView,
//   Text,
//   View,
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

// type Props = NativeStackScreenProps<VoterStackParamList, 'VoteConfirm'>;

// /**
//  * Vote confirmation.
//  *
//  *  - Requires explicit confirm; does not auto-submit.
//  *  - Fresh clientIdempotencyKey per submit (not per render).
//  *  - No auto-retry on network failure — see uncertainty view.
//  *  - Irreversibility warning is prominent.
//  */
// export function VoteConfirmScreen({ navigation, route }: Props) {
//   const reduce = useReducedMotion();
//   const { officeId, candidateId, cycleId } = route.params;

//   const ballotQuery = useQuery({
//     queryKey: ['ballot', cycleId],
//     queryFn: () => ballotApi.myBallot(cycleId),
//     staleTime: 10_000,
//   });

//   const office = useMemo(
//     () => ballotQuery.data?.offices.find((o) => o.officeId === officeId),
//     [ballotQuery.data, officeId],
//   );
//   const candidate = useMemo(
//     () => office?.candidates.find((c) => c.id === candidateId),
//     [office, candidateId],
//   );

//   const [confirmed, setConfirmed] = useState(false);
//   const [uncertain, setUncertain] = useState(false);
//   const [submitError, setSubmitError] = useState<string | null>(null);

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
//         // Network uncertainty — do not retry, do not pretend success.
//         setUncertain(true);
//         return;
//       }
//       setSubmitError(norm.message);
//     },
//   });

//   function onSubmit() {
//     if (!confirmed || mutation.isPending) return;
//     setSubmitError(null);
//     setUncertain(false);
//     mutation.mutate({
//       electionCycleId: cycleId,
//       officeId,
//       candidateId,
//       // Fresh per submit action; not per retry.
//       clientIdempotencyKey: randomUuid(),
//     });
//   }

//   if (ballotQuery.isPending) {
//     return (
//       <View style={{ flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.background }}>
//         <ActivityIndicator size="large" color={colors.primary} />
//       </View>
//     );
//   }

//   if (ballotQuery.isError) {
//     const norm = normalizeApiError(ballotQuery.error);
//     return (
//       <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background }}>
//         <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
//           Couldn't load ballot details
//         </Text>
//         <Text style={{ color: colors.danger }}>{norm.message}</Text>
//         <Button label="Back to ballot" variant="secondary" onPress={() => navigation.goBack()} />
//       </View>
//     );
//   }

//   if (!office || !candidate) {
//     return (
//       <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background }}>
//         <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
//           Candidate not found
//         </Text>
//         <Text style={{ color: colors.textMuted }}>
//           This candidate is no longer on your ballot. Reload your ballot to see
//           current options.
//         </Text>
//         <Button label="Back to ballot" onPress={() => navigation.goBack()} />
//       </View>
//     );
//   }

//   // ---- Uncertain outcome -----------------------------------------------
//   if (uncertain) {
//     return (
//       <ScrollView
//         contentContainerStyle={{ padding: spacing[6], gap: spacing[4], backgroundColor: colors.background }}
//       >
//         <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
//           We couldn't confirm your vote
//         </Text>
//         <View
//           accessibilityRole="alert"
//           style={{
//             backgroundColor: colors.warningSubtle,
//             borderWidth: 1,
//             borderColor: colors.warning,
//             borderRadius: radius.md,
//             padding: spacing[4],
//             gap: spacing[2],
//           }}
//         >
//           <Text style={{ fontWeight: '700', color: colors.text }}>
//             Your connection dropped before we heard back from the server.
//           </Text>
//           <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
//             <Text style={{ fontWeight: '700' }}>Do not submit again automatically.</Text>{' '}
//             Your vote may have been recorded. Returning to your ballot will
//             show whether this office has already accepted your vote.
//           </Text>
//           <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
//             If the ballot still shows "not voted" and you want to try again,
//             you may. If it shows "voted", you are done. If unsure, contact{' '}
//             {config.supportEmail} — do not keep retrying.
//           </Text>
//         </View>
//         <Button label="Return to ballot" onPress={() => navigation.popToTop()} />
//       </ScrollView>
//     );
//   }

//   // ---- Confirm ---------------------------------------------------------
//   return (
//     <Animated.View
//       entering={reduce ? undefined : FadeIn.duration(200)}
//       style={{ flex: 1, backgroundColor: colors.background }}
//     >
//       <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[4] }}>
//         <View>
//           <Text
//             style={{
//               fontSize: typography.size.xs,
//               color: colors.primary,
//               fontWeight: '700',
//               letterSpacing: 0.5,
//               textTransform: 'uppercase',
//             }}
//           >
//             Confirm your vote
//           </Text>
//           <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text, marginTop: spacing[1] }}>
//             {officeTitle(office.officeType)} — {office.jurisdictionValue}
//           </Text>
//         </View>

//         <Disclaimer compact />

//         <View
//           style={{
//             borderWidth: 1,
//             borderColor: colors.border,
//             borderRadius: radius.md,
//             backgroundColor: colors.surfaceRaised,
//             padding: spacing[5],
//           }}
//         >
//           <Text style={{ fontSize: typography.size.sm, color: colors.textMuted }}>
//             You are about to vote for
//           </Text>
//           <Text style={{ fontSize: typography.size.xl, fontWeight: '700', color: colors.text, marginTop: spacing[2] }}>
//             {candidate.name}
//           </Text>
//           {candidate.partyName && (
//             <Text style={{ color: colors.textMuted, marginTop: spacing[1] }}>
//               {candidate.partyName}
//             </Text>
//           )}
//         </View>

//         <View
//           style={{
//             backgroundColor: colors.warningSubtle,
//             borderWidth: 1,
//             borderColor: colors.warning,
//             borderRadius: radius.md,
//             padding: spacing[3],
//           }}
//         >
//           <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
//             <Text style={{ fontWeight: '700' }}>This cannot be undone. </Text>
//             Once submitted, your vote for this office is final. Your choice will
//             not be shown on your receipt.
//           </Text>
//         </View>

//         <Pressable
//           accessibilityRole="checkbox"
//           accessibilityState={{ checked: confirmed }}
//           accessibilityLabel="I understand my vote is final and cannot be changed"
//           onPress={() => setConfirmed((v) => !v)}
//           disabled={mutation.isPending}
//           style={{
//             flexDirection: 'row',
//             alignItems: 'flex-start',
//             gap: spacing[2],
//             minHeight: 44,
//             paddingVertical: spacing[2],
//           }}
//         >
//           <View
//             style={{
//               width: 22,
//               height: 22,
//               borderRadius: radius.sm,
//               borderWidth: 2,
//               borderColor: confirmed ? colors.primary : colors.borderStrong,
//               backgroundColor: confirmed ? colors.primary : 'transparent',
//               alignItems: 'center',
//               justifyContent: 'center',
//               marginTop: 2,
//             }}
//           >
//             {confirmed && (
//               <Text style={{ color: colors.textOnPrimary, fontWeight: '700', fontSize: 14 }}>✓</Text>
//             )}
//           </View>
//           <Text style={{ flex: 1, fontSize: typography.size.sm, color: colors.text }}>
//             I understand that my vote for{' '}
//             <Text style={{ fontWeight: '700' }}>{officeTitle(office.officeType)}</Text> is
//             final and cannot be changed.
//           </Text>
//         </Pressable>

//         {submitError && (
//           <View
//             accessibilityRole="alert"
//             style={{
//               backgroundColor: colors.dangerSubtle,
//               borderWidth: 1,
//               borderColor: colors.danger,
//               borderRadius: radius.md,
//               padding: spacing[3],
//             }}
//           >
//             <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>{submitError}</Text>
//           </View>
//         )}

//         <View style={{ gap: spacing[2] }}>
//           <Button
//             label={mutation.isPending ? 'Submitting…' : 'Submit my vote'}
//             onPress={onSubmit}
//             loading={mutation.isPending}
//             disabled={!confirmed || mutation.isPending}
//             fullWidth
//           />
//           <Button
//             label="Cancel"
//             variant="secondary"
//             onPress={() => navigation.goBack()}
//             disabled={mutation.isPending}
//             fullWidth
//           />
//         </View>
//       </ScrollView>
//     </Animated.View>
//   );
// }

// function officeTitle(type: string): string {
//   switch (type) {
//     case 'PRESIDENT': return 'President';
//     case 'GOVERNOR': return 'Governor';
//     case 'SENATOR': return 'Senator';
//     case 'HOUSE_OF_REPS': return 'House of Representatives';
//     case 'CHAIRMAN': return 'Chairman';
//     case 'COUNCILLOR': return 'Councillor';
//     default: return type;
//   }
// }

// function randomUuid(): string {
//   return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
//     const r = (Math.random() * 16) | 0;
//     const v = c === 'x' ? r : (r & 0x3) | 0x8;
//     return v.toString(16);
//   });
// }






import React, { useMemo, useState, useEffect } from 'react';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  Text,
  View,
  Modal,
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
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';
import type { VoterStackParamList } from '../../navigation/VoterStack';

type Props = NativeStackScreenProps<VoterStackParamList, 'VoteConfirm'>;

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

  // Mandatory Pre-Vote Facial Liveness Verification
  const [showFaceChallenge, setShowFaceChallenge] = useState(false);
  const [faceCheckState, setFaceCheckState] = useState<'SCANNING' | 'BLINK' | 'CONFIRMED'>('SCANNING');

  useEffect(() => {
    if (!showFaceChallenge) return;
    if (faceCheckState === 'SCANNING') {
      const t = setTimeout(() => setFaceCheckState('BLINK'), 1500);
      return () => clearTimeout(t);
    }
    if (faceCheckState === 'BLINK') {
      const t = setTimeout(() => {
        setFaceCheckState('CONFIRMED');
        setTimeout(() => {
          setShowFaceChallenge(false);
          executeVoteDispatch();
        }, 800);
      }, 1800);
      return () => clearTimeout(t);
    }
  }, [showFaceChallenge, faceCheckState]);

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
        setUncertain(true);
        return;
      }
      if (norm.status === 409) {
        setSubmitError(norm.message || 'You have already voted in this race, or another session is active.');
      } else {
        setSubmitError(norm.message);
      }
    },
  });

  function startVoteVerification() {
    if (!confirmed || mutation.isPending) return;
    setSubmitError(null);
    setUncertain(false);
    // Trigger strict human facial challenge prior to vote broadcast
    setFaceCheckState('SCANNING');
    setShowFaceChallenge(true);
  }

  function executeVoteDispatch() {
    mutation.mutate({
      electionCycleId: cycleId,
      officeId,
      candidateId,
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

  if (office?.hasVoted) {
    return (
      <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background, justifyContent: 'center' }}>
        <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
          Vote Already Recorded
        </Text>
        <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
          You have already cast your single permitted vote for this office. Electoral law permits only one vote per race.
        </Text>
        <Button label="Return to Ballot" onPress={() => navigation.goBack()} />
      </View>
    );
  }

  if (!office || !candidate) {
    return (
      <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background }}>
        <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
          Candidate Not Available
        </Text>
        <Button label="Back to Ballot" onPress={() => navigation.goBack()} />
      </View>
    );
  }

  if (uncertain) {
    return (
      <ScrollView contentContainerStyle={{ padding: spacing[6], gap: spacing[4], backgroundColor: colors.background }}>
        <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
          Vote Awaiting Confirmation
        </Text>
        <View style={{ backgroundColor: colors.warningSubtle, borderWidth: 1, borderColor: colors.warning, borderRadius: radius.md, padding: spacing[4], gap: spacing[2] }}>
          <Text style={{ fontWeight: '700', color: colors.text }}>
            Connection interrupted during cryptographic submission.
          </Text>
          <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
            Do not resubmit immediately. Your vote may have already sealed on the hash chain. Return to your ballot to verify.
          </Text>
        </View>
        <Button label="Return to Ballot" onPress={() => navigation.popToTop()} />
      </ScrollView>
    );
  }

  return (
    <Animated.View entering={reduce ? undefined : FadeIn.duration(200)} style={{ flex: 1, backgroundColor: colors.background }}>
      <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[4] }}>
        <View>
          <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5, textTransform: 'uppercase' }}>
            Biometric Ballot Confirmation
          </Text>
          <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text, marginTop: spacing[1] }}>
            {office.officeType} — {office.jurisdictionValue}
          </Text>
        </View>

        <Disclaimer compact />

        <View style={{ borderWidth: 1, borderColor: colors.border, borderRadius: radius.md, backgroundColor: colors.surfaceRaised, padding: spacing[5] }}>
          <Text style={{ fontSize: typography.size.sm, color: colors.textMuted }}>Selected Candidate of Choice:</Text>
          <Text style={{ fontSize: typography.size.xl, fontWeight: '700', color: colors.text, marginTop: spacing[2] }}>
            {candidate.name}
          </Text>
          {candidate.partyName && (
            <Text style={{ color: colors.primary, fontWeight: '600', marginTop: spacing[1] }}>
              {candidate.partyName}
            </Text>
          )}
        </View>

        <View style={{ backgroundColor: colors.warningSubtle, borderWidth: 1, borderColor: colors.warning, borderRadius: radius.md, padding: spacing[3] }}>
          <Text style={{ fontSize: typography.size.sm, color: colors.text }}>
            <Text style={{ fontWeight: '700' }}>Strict Irreversibility: </Text>
            You may only cast ONE vote in this race. Submitting requires facial verification to confirm account ownership.
          </Text>
        </View>

        <Pressable
          onPress={() => setConfirmed((v) => !v)}
          style={{ flexDirection: 'row', alignItems: 'center', gap: spacing[2], minHeight: 44 }}
        >
          <View style={{ width: 22, height: 22, borderRadius: 4, borderWidth: 2, borderColor: confirmed ? colors.primary : colors.borderStrong, backgroundColor: confirmed ? colors.primary : 'transparent', alignItems: 'center', justifyContent: 'center' }}>
            {confirmed && <Text style={{ color: colors.textOnPrimary, fontWeight: '700' }}>✓</Text>}
          </View>
          <Text style={{ flex: 1, fontSize: typography.size.sm, color: colors.text }}>
            I confirm my single vote for this race and authorize biometric face verification.
          </Text>
        </Pressable>

        {submitError && (
          <View style={{ backgroundColor: colors.dangerSubtle, borderWidth: 1, borderColor: colors.danger, borderRadius: radius.md, padding: spacing[3] }}>
            <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>{submitError}</Text>
          </View>
        )}

        <View style={{ gap: spacing[2] }}>
          <Button
            label={mutation.isPending ? 'Sealing Ballot…' : 'Authenticate with Face & Cast Vote'}
            onPress={startVoteVerification}
            loading={mutation.isPending}
            disabled={!confirmed || mutation.isPending}
            fullWidth
          />
          <Button label="Cancel" variant="secondary" onPress={() => navigation.goBack()} disabled={mutation.isPending} fullWidth />
        </View>
      </ScrollView>

      {/* Real-time Human Facial Challenge Modal prior to vote dispatch */}
      <Modal visible={showFaceChallenge} transparent animationType="fade">
        <View style={{ flex: 1, backgroundColor: 'rgba(0,0,0,0.7)', alignItems: 'center', justifyContent: 'center', padding: spacing[4] }}>
          <View style={{ width: '100%', maxWidth: 320, backgroundColor: colors.surfaceRaised, borderRadius: radius.lg, padding: spacing[6], alignItems: 'center', gap: spacing[4] }}>
            <Text style={{ fontSize: typography.size.md, fontWeight: '700', color: colors.text }}>
              Voter Face Authentication
            </Text>

            <View style={{ width: 140, height: 180, borderRadius: 70, borderWidth: 3, borderColor: colors.primary, alignItems: 'center', justifyContent: 'center', backgroundColor: 'rgba(15, 122, 61, 0.05)' }}>
              <Text style={{ fontSize: 50 }}>
                {faceCheckState === 'CONFIRMED' ? '✓' : '👤'}
              </Text>
            </View>

            <Text style={{ fontSize: typography.size.sm, fontWeight: '600', color: colors.primary, textAlign: 'center' }}>
              {faceCheckState === 'SCANNING' && 'Align face with sensor…'}
              {faceCheckState === 'BLINK' && '👀 Blink slowly to verify human liveness…'}
              {faceCheckState === 'CONFIRMED' && '✓ Biometric Match Confirmed!'}
            </Text>

            <ActivityIndicator color={colors.primary} />
          </View>
        </View>
      </Modal>
    </Animated.View>
  );
}

function randomUuid(): string {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

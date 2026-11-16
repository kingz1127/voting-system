// import React, { useState } from 'react';
// import {
//   KeyboardAvoidingView,
//   Platform,
//   ScrollView,
//   Text,
//   View,
// } from 'react-native';
// import { useMutation, useQuery } from '@tanstack/react-query';
// import { useNavigation } from '@react-navigation/native';
// import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
// import type { CandidateRegistrationRequest } from '@nv/shared';
// import { candidateApi } from '../../api/candidateApi';
// import { electionApi } from '../../api/electionApi';
// // import { partyApi } from '../../api/partyApi';
// import { partyApi } from '../../api/partyApi'
// import { normalizeApiError } from '../../api/client';
// import { Button } from '../../components/Button';
// import { TextInput } from '../../components/TextInput';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, radius, spacing, typography } from '../../theme';
// import { config } from '../../constants/config';
// import type { AdminStackParamList } from '../../navigation/AdminStack';
//
// export function CandidateRegistrationScreen() {
//   const navigation = useNavigation<NativeStackNavigationProp<AdminStackParamList>>();
//
//   const cyclesQuery = useQuery({
//     queryKey: ['elections', 'active'],
//     queryFn: () => electionApi.listCycles(),
//     staleTime: 60_000,
//   });
//   const activeCycle = cyclesQuery.data?.find((c) => c.status === 'ACTIVE') ?? null;
//
//   const officesQuery = useQuery({
//     queryKey: ['offices', activeCycle?.id],
//     queryFn: () => electionApi.listOffices({ electionCycleId: activeCycle!.id }),
//     enabled: !!activeCycle,
//     staleTime: 60_000,
//   });
//   const partiesQuery = useQuery({
//     queryKey: ['parties'],
//     queryFn: () => partyApi.list(),
//     staleTime: 5 * 60_000,
//   });
//
//   const [officeId, setOfficeId] = useState('');
//   const [partyId, setPartyId] = useState('');
//   const [name, setName] = useState('');
//   const [manifesto, setManifesto] = useState('');
//   const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
//   const [formError, setFormError] = useState<string | null>(null);
//
//   const selectedOffice = officesQuery.data?.find((o) => o.id === officeId);
//
//   const mutation = useMutation({
//     mutationFn: (payload: CandidateRegistrationRequest) => candidateApi.register(payload),
//     onSuccess: () => {
//       navigation.goBack();
//     },
//     onError: (err) => {
//       const norm = normalizeApiError(err);
//       if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
//       setFormError(norm.message);
//     },
//   });
//
//   function onSubmit() {
//     setFormError(null);
//     const errs: Record<string, string> = {};
//     if (!officeId) errs.officeId = 'Select an office.';
//     if (!partyId) errs.partyId = 'Select a party.';
//     if (!name.trim()) errs.name = 'Enter the candidate name.';
//     setFieldErrors(errs);
//     if (Object.keys(errs).length > 0) return;
//     if (!selectedOffice) return;
//
//     mutation.mutate({
//       name: name.trim(),
//       partyId,
//       officeId,
//       jurisdictionValue: selectedOffice.jurisdictionValue,
//       manifesto: manifesto.trim() || null,
//       photoRef: null,
//     });
//   }
//
//   return (
//     <KeyboardAvoidingView
//       behavior={Platform.OS === 'ios' ? 'padding' : undefined}
//       style={{ flex: 1, backgroundColor: colors.background }}
//     >
//       <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[3] }}>
//         <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5, textTransform: 'uppercase' }}>
//           Register a candidate
//         </Text>
//         <Disclaimer compact />
//
//         {!activeCycle && (
//           <View
//             style={{
//               backgroundColor: colors.warningSubtle,
//               borderWidth: 1,
//               borderColor: colors.warning,
//               borderRadius: radius.md,
//               padding: spacing[3],
//             }}
//           >
//             <Text style={{ color: colors.text, fontSize: typography.size.sm }}>
//               No active election. Candidates can only be registered during an
//               ACTIVE cycle.
//             </Text>
//           </View>
//         )}
//
//         <Picker
//           label="Office"
//           value={officeId}
//           onChange={setOfficeId}
//           error={fieldErrors.officeId}
//           options={(officesQuery.data ?? []).map((o) => ({
//             value: o.id,
//             label: `${officeLabel(o.type)} — ${o.jurisdictionValue}`,
//           }))}
//           placeholder={officesQuery.isPending ? 'Loading offices…' : 'Select an office'}
//           disabled={!activeCycle || mutation.isPending}
//         />
//
//         {selectedOffice && (
//           <Text style={{ fontSize: typography.size.sm, color: colors.textMuted }}>
//             Jurisdiction: <Text style={{ color: colors.text, fontWeight: '600' }}>{selectedOffice.jurisdictionValue}</Text>
//           </Text>
//         )}
//
//         <Picker
//           label="Party"
//           value={partyId}
//           onChange={setPartyId}
//           error={fieldErrors.partyId}
//           options={(partiesQuery.data ?? []).map((p) => ({ value: p.id, label: p.name }))}
//           placeholder={partiesQuery.isPending ? 'Loading parties…' : 'Select a party'}
//           disabled={mutation.isPending}
//         />
//
//         <TextInput
//           label="Candidate name"
//           value={name}
//           onChangeText={setName}
//           error={fieldErrors.name}
//           editable={!mutation.isPending}
//         />
//         <TextInput
//           label="Manifesto (optional)"
//           value={manifesto}
//           onChangeText={setManifesto}
//           editable={!mutation.isPending}
//           multiline
//         />
//
//         {formError && (
//           <View
//             style={{
//               backgroundColor: colors.dangerSubtle,
//               borderWidth: 1,
//               borderColor: colors.danger,
//               padding: spacing[2],
//               borderRadius: 8,
//             }}
//           >
//             <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>
//               {formError}
//             </Text>
//           </View>
//         )}
//
//         <Button
//           label={mutation.isPending ? 'Registering…' : 'Register candidate'}
//           onPress={onSubmit}
//           loading={mutation.isPending}
//           disabled={mutation.isPending || !activeCycle}
//           fullWidth
//         />
//         <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center' }}>
//           Photo upload is not available on mobile — the candidate is created
//           without a photo. Support: {config.supportEmail}
//         </Text>
//       </ScrollView>
//     </KeyboardAvoidingView>
//   );
// }
//
// function Picker({
//   label,
//   value,
//   onChange,
//   options,
//   placeholder,
//   error,
//   disabled,
// }: {
//   label: string;
//   value: string;
//   onChange: (v: string) => void;
//   options: { value: string; label: string }[];
//   placeholder: string;
//   error?: string;
//   disabled?: boolean;
// }) {
//   // Simple inline picker — press the row to cycle through options.
//   // A real dropdown needs @react-native-picker/picker, which we're not
//   // adding as a dependency just for this screen. This is honest: it
//   // works, it's not pretty, and the completion report notes it.
//   const current = options.find((o) => o.value === value);
//   const next = () => {
//     const idx = options.findIndex((o) => o.value === value);
//     const nextOpt = options[(idx + 1) % options.length];
//     onChange(nextOpt?.value ?? '');
//   };
//   return (
//     <View>
//       <Text style={{ fontSize: typography.size.sm, fontWeight: '500', color: colors.text, marginBottom: 4 }}>
//         {label}
//       </Text>
//       <View
//         style={{
//           borderWidth: 1,
//           borderColor: error ? colors.danger : colors.border,
//           borderRadius: radius.md,
//           padding: spacing[3],
//           minHeight: 44,
//           justifyContent: 'center',
//           backgroundColor: colors.surfaceRaised,
//         }}
//       >
//         <Text
//           onPress={disabled ? undefined : next}
//           style={{ color: current ? colors.text : colors.textMuted, fontSize: typography.size.md }}
//         >
//           {current?.label ?? placeholder}
//         </Text>
//       </View>
//       {error && (
//         <Text style={{ marginTop: 4, color: colors.danger, fontSize: typography.size.xs }}>
//           {error}
//         </Text>
//       )}
//     </View>
//   );
// }
//
// function officeLabel(type: string): string {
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


import React, { useState } from 'react';
import {
  KeyboardAvoidingView,
  Platform,
  ScrollView,
  Text,
  View,
  StyleSheet,
} from 'react-native';
import { useMutation, useQuery } from '@tanstack/react-query';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { CandidateRegistrationRequest } from '@nv/shared';
import { candidateApi } from '../../api/candidateApi';
import { electionApi } from '../../api/electionApi';
import { partyApi } from '../../api/partyApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import type { AdminStackParamList } from '../../navigation/AdminStack';

export function CandidateRegistrationScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<AdminStackParamList>>();

  const cyclesQuery = useQuery({
    queryKey: ['elections', 'active'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 60_000,
  });
  const activeCycle = cyclesQuery.data?.find((c) => c.status === 'ACTIVE') ?? null;

  const officesQuery = useQuery({
    queryKey: ['offices', activeCycle?.id],
    queryFn: () => electionApi.listOffices({ electionCycleId: activeCycle!.id }),
    enabled: !!activeCycle,
    staleTime: 60_000,
  });
  const partiesQuery = useQuery({
    queryKey: ['parties'],
    queryFn: () => partyApi.list(),
    staleTime: 5 * 60_000,
  });

  const [officeId, setOfficeId] = useState('');
  const [partyId, setPartyId] = useState('');
  const [name, setName] = useState('');
  const [manifesto, setManifesto] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  const selectedOffice = officesQuery.data?.find((o) => o.id === officeId);

  const mutation = useMutation({
    mutationFn: (payload: CandidateRegistrationRequest) => candidateApi.register(payload),
    onSuccess: () => navigation.goBack(),
    onError: (err) => {
      const norm = normalizeApiError(err);
      if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
      setFormError(norm.message);
    },
  });

  function onSubmit() {
    setFormError(null);
    const errs: Record<string, string> = {};
    if (!officeId) errs.officeId = 'Select an accredited office.';
    if (!partyId) errs.partyId = 'Select a certified party.';
    if (!name.trim()) errs.name = 'Enter candidate legal full name.';
    setFieldErrors(errs);
    if (Object.keys(errs).length > 0) return;
    if (!selectedOffice) return;

    mutation.mutate({
      name: name.trim(),
      partyId,
      officeId,
      jurisdictionValue: selectedOffice.jurisdictionValue,
      manifesto: manifesto.trim() || null,
      photoRef: null,
    });
  }

  return (
    <KeyboardAvoidingView
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      style={{ flex: 1, backgroundColor: colors.background }}
    >
      <ScrollView contentContainerStyle={styles.container}>
        <View>
          <Text style={styles.kicker}>ACCREDITATION MODULE</Text>
          <Text style={styles.title}>Register Candidate</Text>
          <Text style={styles.sub}>Submit nomination dossier to the sovereign election cycle.</Text>
        </View>

        <Disclaimer compact />

        {!activeCycle && (
          <View style={styles.warnCard}>
            <Text style={{ color: colors.warning, fontWeight: '700', fontSize: typography.size.sm }}>
              No Active Electoral Cycle
            </Text>
            <Text style={{ color: colors.textMuted, fontSize: typography.size.xs, marginTop: 2 }}>
              Candidate registration is locked until INEC opens the candidate nomination window.
            </Text>
          </View>
        )}

        <TextInput
          label="Candidate Full Legal Name"
          placeholder="e.g. Dr. Chukwuemeka Adebayo"
          value={name}
          onChangeText={setName}
          error={fieldErrors.name}
          editable={!mutation.isPending && !!activeCycle}
        />

        <TextInput
          label="Campaign Manifesto Key Takeaways (Optional)"
          placeholder="e.g. Municipal solar grid acceleration, digital youth enterprise endowments..."
          value={manifesto}
          onChangeText={setManifesto}
          editable={!mutation.isPending && !!activeCycle}
          multiline
        />

        {formError && (
          <View style={styles.errCard}>
            <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>{formError}</Text>
          </View>
        )}

        <Button
          label={mutation.isPending ? 'Committing Dossier…' : 'Submit Candidate for Review'}
          onPress={onSubmit}
          loading={mutation.isPending}
          disabled={mutation.isPending || !activeCycle}
          fullWidth
        />
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  container: { padding: spacing[4], gap: spacing[4], backgroundColor: colors.background },
  kicker: { fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5 },
  title: { fontSize: typography.size['2xl'], fontWeight: '800', color: colors.text },
  sub: { fontSize: typography.size.xs, color: colors.textMuted },
  warnCard: { backgroundColor: colors.warningSubtle, borderWidth: 1, borderColor: colors.warning, borderRadius: radius.md, padding: spacing[3] },
  errCard: { backgroundColor: colors.dangerSubtle, borderWidth: 1, borderColor: colors.danger, borderRadius: radius.md, padding: spacing[3] },
});
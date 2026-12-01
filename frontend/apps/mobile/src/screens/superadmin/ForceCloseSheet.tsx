import React, { useState } from 'react';
import { KeyboardAvoidingView, Modal, Platform, Pressable, ScrollView, Text, TextInput, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { electionAdminApi } from '../../api/electionAdminApi';
import { normalizeApiError } from '../../api/client';
import type { ElectionCycleResponse } from '../../api/types.hub';
import { ActionButton } from '../../components/ActionButton';
import { Notice } from '../../components/AuthScaffold';
import { HoldToConfirmButton } from '../../components/HoldToConfirmButton';
import { Icon } from '../../components/Icon';
import { colors, radius } from '../../theme';
import { canForceClose, confirmPhrase, REASON_MAX, reasonError } from '../../utils/forceClose';

const WIPED = [
  { icon: 'how_to_vote', text: 'Every vote cast, and every voter\u2019s "has voted" mark' },
  { icon: 'link', text: 'The whole hash-chained tally' },
  { icon: 'analytics', text: 'All live results (apps are told to clear them at once)' },
  { icon: 'groups', text: 'Every candidate, and their uploaded photos' },
];

function Field({ label, children, hint }: { label: string; children: React.ReactNode; hint?: string }) {
  return (
    <View style={{ gap: 6 }}>
      <Text style={{ color: colors.textMuted, fontSize: 11, fontWeight: '700', letterSpacing: 0.6, textTransform: 'uppercase' }}>{label}</Text>
      {children}
      {!!hint && <Text style={{ color: colors.textDisabled, fontSize: 12 }}>{hint}</Text>}
    </View>
  );
}

export function ForceCloseSheet({
  cycle,
  visible,
  onDismiss,
  onClosed,
}: {
  cycle: ElectionCycleResponse;
  visible: boolean;
  onDismiss: () => void;
  onClosed: (updated: ElectionCycleResponse) => void;
}) {
  const insets = useSafeAreaInsets();
  const [reason, setReason] = useState('');
  const [typed, setTyped] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState<ElectionCycleResponse | null>(null);
  const [touched, setTouched] = useState(false);

  const phrase = confirmPhrase(cycle.year);
  const ready = canForceClose(reason, typed, cycle.year, password);

  function reset() {
    setReason('');
    setTyped('');
    setPassword('');
    setError(null);
    setDone(null);
    setTouched(false);
    setBusy(false);
  }

  function dismiss() {
    if (busy) return;
    const finished = done;
    reset();
    if (finished) onClosed(finished);
    else onDismiss();
  }

  async function submit() {
    if (!ready || busy) return;
    setBusy(true);
    setError(null);
    let stage: 'password' | 'close' = 'password';
    try {
      // 1) prove it is really you, right now (auth-service checks the password)
      const { stepUpToken } = await electionAdminApi.stepUp(password, cycle.id);
      setPassword(''); // never keep the password longer than needed
      // 2) close, carrying that proof
      stage = 'close';
      const updated = await electionAdminApi.forceClose(cycle.id, reason.trim(), stepUpToken);
      setDone(updated);
    } catch (e) {
      const n = normalizeApiError(e);
      if (stage === 'password') {
        setPassword('');
        if (n.status === 400) setError('Incorrect password. Try again.');
        else if (n.status === 429) setError(n.message);
        else if (n.status === 503) setError('Password confirmation is not set up on the server yet. Ask your administrator to set STEPUP_SECRET.');
        else setError(n.message);
      } else if (n.status === 403) {
        setPassword('');
        setError('The password confirmation expired or is not valid. Enter your password and hold again.');
      } else if (n.status === 409 || n.status === 400) {
        setError(`${n.message} Pull to refresh the list: this election may already be closed.`);
      } else {
        setError(n.message);
      }
    } finally {
      setBusy(false);
    }
  }

  const box = (focusedErr: boolean) => ({
    borderRadius: radius.md,
    backgroundColor: colors.surfaceLowest,
    borderWidth: 1,
    borderColor: focusedErr ? colors.danger : 'transparent',
    paddingHorizontal: 12,
    color: colors.text,
    fontSize: 15,
  });

  return (
    <Modal visible={visible} transparent animationType="slide" onRequestClose={dismiss} statusBarTranslucent>
      <Pressable style={{ flex: 1, backgroundColor: colors.overlay }} onPress={dismiss} accessibilityLabel="Close" />
      <KeyboardAvoidingView behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <View style={{ maxHeight: '92%', backgroundColor: colors.surfaceHigh, borderTopLeftRadius: 20, borderTopRightRadius: 20, paddingTop: 10 }}>
          <View style={{ alignSelf: 'center', width: 44, height: 5, borderRadius: 3, backgroundColor: colors.surfaceHighest, marginBottom: 6 }} />
          <ScrollView keyboardShouldPersistTaps="handled" contentContainerStyle={{ padding: 20, paddingBottom: insets.bottom + 20, gap: 16 }}>
            {done ? (
              <>
                <View style={{ alignItems: 'center', gap: 10 }}>
                  <View style={{ width: 64, height: 64, borderRadius: 32, backgroundColor: colors.primaryContainer, alignItems: 'center', justifyContent: 'center' }}>
                    <Icon name="check" size={36} color={colors.textOnContainer} />
                  </View>
                  <Text style={{ color: colors.text, fontSize: 20, fontWeight: '800' }}>Election closed early</Text>
                </View>
                <Notice icon="info">
                  The {done.year} election is now force-closed. Wiping its votes, tally, live results, candidates and photos is running in
                  the background and normally finishes within seconds. Voters now see that it was force-closed, with your reason.
                </Notice>
                <ActionButton label="Done" onPress={dismiss} />
              </>
            ) : (
              <>
                <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
                  <Icon name="warning" size={28} color={colors.danger} />
                  <Text style={{ flex: 1, color: colors.text, fontSize: 20, fontWeight: '800' }}>Close the {cycle.year} election early</Text>
                </View>

                <View accessibilityRole="alert" style={{ padding: 14, gap: 10, borderRadius: radius.lg, backgroundColor: colors.dangerSubtle }}>
                  <Text style={{ color: colors.danger, fontSize: 15, fontWeight: '800' }}>This cannot be undone.</Text>
                  <Text style={{ color: colors.text, fontSize: 13, lineHeight: 19 }}>It permanently deletes:</Text>
                  {WIPED.map((w) => (
                    <View key={w.text} style={{ flexDirection: 'row', gap: 8 }}>
                      <Icon name={w.icon} size={16} color={colors.danger} style={{ marginTop: 2 }} />
                      <Text style={{ flex: 1, color: colors.text, fontSize: 13, lineHeight: 19 }}>{w.text}</Text>
                    </View>
                  ))}
                  <Text style={{ color: colors.textMuted, fontSize: 12, lineHeight: 18 }}>
                    Kept: the election record, shown to everyone as force-closed with your reason and account ID, and a permanent audit log.
                    Use this only if the election is compromised. A normal election closes by itself at its end time and keeps its results.
                  </Text>
                </View>

                <Field label="Reason (shown publicly)" hint={`${reason.trim().length}/${REASON_MAX}`}>
                  <TextInput
                    value={reason}
                    onChangeText={(v) => {
                      setReason(v.slice(0, REASON_MAX));
                      setTouched(true);
                    }}
                    multiline
                    editable={!busy}
                    placeholder="e.g. Suspected tampering with the tally service"
                    placeholderTextColor={colors.textDisabled}
                    selectionColor={colors.primary}
                    accessibilityLabel="Reason"
                    style={[box(touched && reasonError(reason) !== null), { minHeight: 84, paddingVertical: 10, textAlignVertical: 'top' }]}
                  />
                  {touched && reasonError(reason) !== null && <Text style={{ color: colors.danger, fontSize: 12 }}>{reasonError(reason)}</Text>}
                </Field>

                <Field label={`Type ${phrase} to unlock`}>
                  <TextInput
                    value={typed}
                    onChangeText={setTyped}
                    editable={!busy}
                    autoCapitalize="characters"
                    autoCorrect={false}
                    placeholder={phrase}
                    placeholderTextColor={colors.textDisabled}
                    selectionColor={colors.primary}
                    accessibilityLabel={`Type ${phrase} to unlock`}
                    style={[box(false), { height: 48 }]}
                  />
                </Field>

                <Field label="Your password" hint="Checked by the login service. Needed for every close, even if you are signed in.">
                  <TextInput
                    value={password}
                    onChangeText={setPassword}
                    editable={!busy}
                    secureTextEntry
                    autoCapitalize="none"
                    autoCorrect={false}
                    autoComplete="password"
                    textContentType="password"
                    placeholder="Password"
                    placeholderTextColor={colors.textDisabled}
                    selectionColor={colors.primary}
                    accessibilityLabel="Your password"
                    style={[box(false), { height: 48 }]}
                  />
                </Field>

                {!!error && <Notice icon="error" tone="danger">{error}</Notice>}

                <HoldToConfirmButton label="Hold 3 seconds to close the election" icon="gpp_bad" disabled={!ready} loading={busy} onComplete={submit} />
                <ActionButton tone="ghost" label="Cancel" onPress={dismiss} disabled={busy} />
              </>
            )}
          </ScrollView>
        </View>
      </KeyboardAvoidingView>
    </Modal>
  );
}

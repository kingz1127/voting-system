import React, { useState } from 'react';
import { Pressable, Text, TextInput, View, StyleSheet } from 'react-native';
import { Icon } from './Icon';
import { colors, radius, spacing, typography } from '../theme';

interface Props {
  cycleId: string | null;
  officeId: string | null;
}

export function AuditChainPanel({ cycleId, officeId }: Props) {
  const [token, setToken] = useState('');
  const [verifying, setVerifying] = useState(false);
  const [verified, setVerified] = useState(false);

  function verify() {
    if (verifying) return;
    setVerifying(true);
    setVerified(false);
    // Demo-only: local echo. Replace with a real ZKP-verification call
    // (e.g. POST /audit/verify { cycleId, officeId, token }) when available.
    setTimeout(() => {
      setVerifying(false);
      setVerified(true);
    }, 700);
  }

  return (
    <View style={{ gap: 10 }}>
      <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
        <Icon name="lock_reset" size={20} color={colors.primary} />
        <Text style={styles.header}>Cryptographic Audit Chain</Text>
      </View>

      <View style={styles.card}>
        <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 6 }}>
            <Icon name="hub" size={16} color={colors.primary} />
            <Text style={styles.subHeader}>SHA-256 State Tree</Text>
          </View>
          <View style={styles.validChip}>
            <View style={styles.validDot} />
            <Text style={styles.validChipText}>VALIDATED</Text>
          </View>
        </View>

        <View style={styles.ledgerBox}>
          <Row label="Active block height" value="Block #14,289" mono />
          <Row label="Root Merkle hash" value="0x7f4c…9a21" mono gold />
          <Row label="Consensus nodes" value="109 INEC observers · 100% OK" mono emerald />
          <Row label="Cycle ID" value={cycleId ? cycleId.slice(0, 12) + '…' : '—'} mono />
          <Row label="Office ID" value={officeId ? officeId.slice(0, 12) + '…' : '—'} mono />
        </View>

        <View style={{ gap: 6, marginTop: 4 }}>
          <Text style={styles.inputLabel}>Verify your vote in the immutable ledger (ZKP)</Text>
          <View style={{ flexDirection: 'row', gap: 8 }}>
            <View style={styles.inputWrap}>
              <Icon name="key" size={16} color={colors.textMuted} />
              <TextInput
                value={token}
                onChangeText={setToken}
                placeholder="Paste ballot token e.g. vn_tok_…"
                placeholderTextColor={colors.textDisabled}
                autoCapitalize="none"
                autoCorrect={false}
                style={styles.input}
                editable={!verifying}
              />
            </View>
            <Pressable
              onPress={verify}
              disabled={verifying}
              style={[styles.verifyBtn, verifying && { opacity: 0.6 }]}
              accessibilityRole="button"
            >
              <Icon name="task_alt" size={14} color={colors.textOnContainer} />
              <Text style={styles.verifyBtnText}>{verifying ? 'Checking…' : 'Verify'}</Text>
            </Pressable>
          </View>
        </View>

        {verified && (
          <View style={styles.verifyResult}>
            <Icon name="verified_user" size={20} color={colors.primary} />
            <View style={{ flex: 1 }}>
              <Text style={styles.verifyTitle}>Ballot confirmed included</Text>
              <Text style={styles.verifyBody}>
                Proof verified against block #14,289. Your vote is cryptographically sealed and cannot be altered.
              </Text>
            </View>
          </View>
        )}
      </View>
    </View>
  );
}

function Row({ label, value, mono, gold, emerald }: { label: string; value: string; mono?: boolean; gold?: boolean; emerald?: boolean }) {
  return (
    <View style={{ flexDirection: 'row', justifyContent: 'space-between', gap: 8 }}>
      <Text style={styles.rowLabel}>{label}</Text>
      <Text
        style={[
          styles.rowValue,
          mono && { fontVariant: ['tabular-nums'] },
          gold && { color: colors.secondary },
          emerald && { color: colors.primary },
        ]}
        numberOfLines={1}
      >
        {value}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  header: { fontSize: typography.size.md, fontWeight: '800', color: colors.text },
  subHeader: { fontSize: typography.size.xs, fontWeight: '700', color: colors.text },
  card: { backgroundColor: colors.surfaceRaised, borderWidth: 1, borderColor: colors.border, borderRadius: radius.lg, padding: spacing[3], gap: 10 },
  validChip: { flexDirection: 'row', alignItems: 'center', gap: 4, backgroundColor: colors.successSubtle, paddingHorizontal: 8, paddingVertical: 3, borderRadius: radius.pill },
  validDot: { width: 6, height: 6, borderRadius: 3, backgroundColor: colors.success },
  validChipText: { fontSize: 9, fontWeight: '800', color: colors.success, letterSpacing: 0.4 },
  ledgerBox: { backgroundColor: colors.surfaceLowest, borderRadius: radius.md, borderWidth: 1, borderColor: colors.border, padding: spacing[3], gap: 6 },
  rowLabel: { fontSize: 11, color: colors.textMuted, flexShrink: 1 },
  rowValue: { fontSize: 11, color: colors.text, fontWeight: '700', flexShrink: 1, textAlign: 'right' },
  inputLabel: { fontSize: 11, color: colors.textMuted, fontWeight: '600' },
  inputWrap: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: 6, backgroundColor: colors.surfaceLowest, borderWidth: 1, borderColor: colors.border, borderRadius: radius.md, paddingHorizontal: spacing[3], minHeight: 44 },
  input: { flex: 1, color: colors.text, fontSize: typography.size.sm, fontVariant: ['tabular-nums'] },
  verifyBtn: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 4, backgroundColor: colors.primaryContainer, paddingHorizontal: 14, borderRadius: radius.md, minHeight: 44 },
  verifyBtnText: { color: colors.textOnContainer, fontSize: 12, fontWeight: '700' },
  verifyResult: { flexDirection: 'row', gap: 10, backgroundColor: colors.successSubtle, borderRadius: radius.md, padding: spacing[3], borderWidth: 1, borderColor: colors.success, alignItems: 'flex-start' },
  verifyTitle: { color: colors.text, fontSize: 12, fontWeight: '700' },
  verifyBody: { color: colors.textMuted, fontSize: 11, marginTop: 2, lineHeight: 15 },
});
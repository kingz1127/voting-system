import React from 'react';
import { Modal, Pressable, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import type { StoredReceipt } from '../../../services/secureStorage';
import { ActionButton } from '../../../components/ActionButton';
import { Notice } from '../../../components/AuthScaffold';
import { Icon } from '../../../components/Icon';
import { colors } from '../../../theme';
import { formatDateTime, titleCase } from '../../../utils/format';
import { officeMeta } from '../officeMeta';

export function ReceiptSheet({
  receipt,
  justCast,
  nextLabel,
  onNext,
  onClose,
}: {
  receipt: StoredReceipt | null;
  justCast: boolean;
  nextLabel?: string;
  onNext?: () => void;
  onClose: () => void;
}) {
  const insets = useSafeAreaInsets();
  return (
    <Modal visible={!!receipt} transparent animationType="slide" onRequestClose={onClose} statusBarTranslucent>
      <Pressable style={{ flex: 1, backgroundColor: colors.overlay }} onPress={onClose} accessibilityLabel="Close" />
      {receipt && (
        <View style={{ backgroundColor: colors.surfaceHigh, borderTopLeftRadius: 20, borderTopRightRadius: 20, padding: 20, paddingBottom: insets.bottom + 16, gap: 14 }}>
          <View style={{ alignSelf: 'center', width: 44, height: 5, borderRadius: 3, backgroundColor: colors.surfaceHighest }} />
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
            <View style={{ width: 36, height: 36, borderRadius: 18, backgroundColor: colors.primary, alignItems: 'center', justifyContent: 'center' }}>
              <Icon name="verified" size={22} color={colors.textOnPrimary} />
            </View>
            <Text style={{ color: colors.text, fontSize: 18, fontWeight: '700' }}>{justCast ? 'Vote recorded' : 'Ballot receipt'}</Text>
          </View>

          <View style={{ padding: 14, gap: 10, borderRadius: 12, backgroundColor: colors.surface }}>
            <Row label="Contest" value={officeMeta(receipt.officeType).label} />
            <Row label="Jurisdiction" value={titleCase(receipt.jurisdictionValue)} />
            <Row label="Cast at" value={formatDateTime(receipt.castAt)} />
            <View style={{ gap: 4 }}>
              <Text style={{ color: colors.textMuted, fontSize: 12 }}>Ballot token</Text>
              <Text selectable style={{ color: colors.secondary, fontSize: 13, fontWeight: '700', letterSpacing: 0.4 }}>{receipt.ballotToken}</Text>
              <Text style={{ color: colors.textDisabled, fontSize: 11 }}>Press and hold the token to copy it.</Text>
            </View>
          </View>

          <Notice icon="lock">This token proves you voted. It is not linked to your identity and cannot reveal who you voted for, so this app does not store or show your choice.</Notice>

          {onNext && nextLabel && <ActionButton label={nextLabel} trailingIcon="arrow_forward" onPress={onNext} />}
          <ActionButton tone="ghost" label="Close" onPress={onClose} />
        </View>
      )}
    </Modal>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <View style={{ flexDirection: 'row', justifyContent: 'space-between', gap: 12 }}>
      <Text style={{ color: colors.textMuted, fontSize: 13 }}>{label}</Text>
      <Text style={{ color: colors.text, fontSize: 13, fontWeight: '600', flexShrink: 1, textAlign: 'right' }}>{value}</Text>
    </View>
  );
}

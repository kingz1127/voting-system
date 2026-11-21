import React from 'react';
import { Modal, Pressable, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors } from '../theme';
import { ActionButton } from './ActionButton';
import { Icon } from './Icon';

const POINTS: { icon: string; text: string }[] = [
  { icon: 'my_location', text: 'We take one GPS reading when you cast a vote, to confirm you are inside the area you registered in.' },
  { icon: 'vpn_lock', text: 'We also check that your connection is not a VPN or proxy, and that it comes from Nigeria.' },
  { icon: 'lock', text: 'Your coordinates are used for that single check and are not stored. They are never linked to who you vote for.' },
];

export function GeoConsentSheet({ visible, onAnswer }: { visible: boolean; onAnswer: (ok: boolean) => void }) {
  const insets = useSafeAreaInsets();
  return (
    <Modal visible={visible} transparent animationType="slide" onRequestClose={() => onAnswer(false)} statusBarTranslucent>
      <Pressable style={{ flex: 1, backgroundColor: colors.overlay }} onPress={() => onAnswer(false)} accessibilityLabel="Close" />
      <View style={{ backgroundColor: colors.surfaceHigh, borderTopLeftRadius: 20, borderTopRightRadius: 20, padding: 20, paddingBottom: insets.bottom + 16, gap: 14 }}>
        <View style={{ alignSelf: 'center', width: 44, height: 5, borderRadius: 3, backgroundColor: colors.surfaceHighest }} />
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
          <View style={{ width: 40, height: 40, borderRadius: 20, backgroundColor: colors.primarySubtle, alignItems: 'center', justifyContent: 'center' }}>
            <Icon name="location_on" size={22} color={colors.primary} />
          </View>
          <Text style={{ flex: 1, color: colors.text, fontSize: 18, fontWeight: '700' }}>Confirm your location to vote</Text>
        </View>
        {POINTS.map((p) => (
          <View key={p.icon} style={{ flexDirection: 'row', gap: 10 }}>
            <Icon name={p.icon} size={18} color={colors.secondary} style={{ marginTop: 2 }} />
            <Text style={{ flex: 1, color: colors.textMuted, fontSize: 13, lineHeight: 19 }}>{p.text}</Text>
          </View>
        ))}
        <ActionButton label="Allow and continue" icon="check" onPress={() => onAnswer(true)} />
        <ActionButton tone="ghost" label="Not now" onPress={() => onAnswer(false)} />
      </View>
    </Modal>
  );
}

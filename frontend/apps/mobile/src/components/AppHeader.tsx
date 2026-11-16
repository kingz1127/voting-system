import React from 'react';
import { Pressable, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors } from '../theme';
import { Icon } from './Icon';

/** Top bar from the design: brand left, session pill + avatar right. */
export function AppHeader({ initials, onAvatarPress }: { initials: string; onAvatarPress: () => void }) {
  const insets = useSafeAreaInsets();
  return (
    <View style={{ paddingTop: insets.top, backgroundColor: 'rgba(13,21,19,0.92)' }}>
      <View style={{ height: 56, paddingHorizontal: 16, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' }}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
          <View style={{ width: 32, height: 32, borderRadius: 16, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center' }}>
            <Icon name="how_to_vote" size={18} color={colors.primary} />
          </View>
          <View>
            <View style={{ flexDirection: 'row', alignItems: 'center', gap: 4 }}>
              <Text style={{ color: colors.text, fontSize: 17, fontWeight: '700' }}>VoteNaija</Text>
              <Icon name="verified_user" size={16} color={colors.primary} />
            </View>
            <Text style={{ color: colors.primary, fontSize: 10, fontWeight: '700', letterSpacing: 1 }}>SECURE SESSION</Text>
          </View>
        </View>
        <Pressable
          onPress={onAvatarPress}
          accessibilityRole="button"
          accessibilityLabel="Account menu"
          style={{ width: 40, height: 40, borderRadius: 20, backgroundColor: colors.primaryContainer, alignItems: 'center', justifyContent: 'center' }}
        >
          <Text style={{ color: colors.textOnContainer, fontSize: 14, fontWeight: '800' }}>{initials || '?'}</Text>
        </Pressable>
      </View>
    </View>
  );
}

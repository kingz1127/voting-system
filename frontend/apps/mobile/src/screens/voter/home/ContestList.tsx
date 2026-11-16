import React from 'react';
import { Text, View } from 'react-native';
import type { OfficeOnBallot } from '../../../api/types.hub';
import { officeMeta } from '../officeMeta';
import { Icon } from '../../../components/Icon';
import { colors } from '../../../theme';
import { titleCase } from '../../../utils/format';

export function ContestList({ offices }: { offices: OfficeOnBallot[] }) {
  return (
    <View style={{ gap: 6 }}>
      {offices.map((o) => {
        const meta = officeMeta(o.officeType);
        return (
          <View key={o.officeId} style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', padding: 10, borderRadius: 10, backgroundColor: colors.surface }}>
            <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10, flex: 1, minWidth: 0 }}>
              <Icon name={meta.icon} size={20} color={o.hasVoted ? colors.primary : colors.secondary} />
              <View style={{ flex: 1, minWidth: 0 }}>
                <Text numberOfLines={1} style={{ color: colors.text, fontSize: 14, fontWeight: '600' }}>{meta.label}</Text>
                <Text numberOfLines={1} style={{ color: colors.textMuted, fontSize: 12 }}>
                  {titleCase(o.jurisdictionValue)} · {o.candidates.length} candidate{o.candidates.length === 1 ? '' : 's'}
                </Text>
              </View>
            </View>
            <View style={{ flexDirection: 'row', alignItems: 'center', gap: 4, paddingHorizontal: 8, paddingVertical: 3, borderRadius: 6, backgroundColor: o.hasVoted ? colors.successSubtle : colors.warningSubtle }}>
              <Icon name={o.hasVoted ? 'check_circle' : 'radio_button_unchecked'} size={13} color={o.hasVoted ? colors.primary : colors.secondary} />
              <Text style={{ color: o.hasVoted ? colors.primary : colors.secondary, fontSize: 11, fontWeight: '700' }}>{o.hasVoted ? 'Voted' : 'Open'}</Text>
            </View>
          </View>
        );
      })}
    </View>
  );
}

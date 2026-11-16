import React, { useState } from 'react';
import { Pressable, Text, View } from 'react-native';
import type { CandidateOnBallot } from '../../../api/types.hub';
import type { CandidateResponse, PartyResponse } from '../../../api/types.ballot';
import { Icon } from '../../../components/Icon';
import { RemoteImage } from '../../../components/RemoteImage';
import { colors, radius } from '../../../theme';
import { initials } from '../../../utils/format';

export function CandidateCard({
  candidate,
  party,
  detail,
  selected,
  locked,
  onSelect,
}: {
  candidate: CandidateOnBallot;
  party?: PartyResponse;
  detail?: CandidateResponse;
  selected: boolean;
  locked: boolean;
  onSelect: () => void;
}) {
  const [open, setOpen] = useState(false);
  const manifesto = detail?.manifesto?.trim();

  return (
    <Pressable
      onPress={onSelect}
      disabled={locked}
      accessibilityRole="radio"
      accessibilityState={{ selected, disabled: locked }}
      accessibilityLabel={`${candidate.name}${party ? `, ${party.name}` : ''}`}
      style={{
        padding: 14,
        gap: 10,
        borderRadius: radius.xl,
        backgroundColor: selected ? colors.surfaceHigh : colors.surfaceRaised,
        borderWidth: 1.5,
        borderColor: selected ? colors.primary : 'transparent',
        opacity: locked ? 0.6 : 1,
      }}
    >
      <View style={{ flexDirection: 'row', gap: 12, alignItems: 'center' }}>
        <RemoteImage uri={detail?.photoRef} size={56} radius={14} fallback={initials(candidate.name)} />
        <View style={{ flex: 1, minWidth: 0, gap: 4 }}>
          <Text numberOfLines={2} style={{ color: colors.text, fontSize: 16, fontWeight: '700' }}>{candidate.name}</Text>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 6 }}>
            {party && <RemoteImage uri={party.logoRef} size={20} radius={5} fallback={party.abbreviation.slice(0, 1)} fontSize={11} />}
            <View style={{ paddingHorizontal: 8, paddingVertical: 2, borderRadius: 5, backgroundColor: selected ? colors.primaryContainer : colors.surfaceBright }}>
              <Text style={{ color: selected ? colors.textOnContainer : colors.text, fontSize: 11, fontWeight: '800', letterSpacing: 0.5 }}>
                {party ? party.abbreviation : '···'}
              </Text>
            </View>
            {party && <Text numberOfLines={1} style={{ flex: 1, color: colors.textMuted, fontSize: 12 }}>{party.name}</Text>}
          </View>
        </View>
        <View
          style={{
            width: 26,
            height: 26,
            borderRadius: 13,
            alignItems: 'center',
            justifyContent: 'center',
            backgroundColor: selected ? colors.primary : colors.surfaceHighest,
          }}
        >
          {selected && <Icon name="check" size={18} color={colors.textOnPrimary} />}
        </View>
      </View>

      {!!manifesto && (
        <View style={{ padding: 10, gap: 6, borderRadius: radius.lg, backgroundColor: 'rgba(8,16,14,0.6)' }}>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 6 }}>
            <Icon name="description" size={15} color={colors.tertiary} />
            <Text style={{ color: colors.textMuted, fontSize: 11, fontWeight: '700' }}>Manifesto</Text>
          </View>
          <Text numberOfLines={open ? undefined : 3} style={{ color: colors.text, fontSize: 13, lineHeight: 19 }}>{manifesto}</Text>
          {manifesto.length > 120 && (
            <Pressable onPress={() => setOpen((o) => !o)} hitSlop={8} accessibilityRole="button" style={{ alignSelf: 'flex-start', flexDirection: 'row', alignItems: 'center', gap: 2 }}>
              <Text style={{ color: colors.primary, fontSize: 12, fontWeight: '700' }}>{open ? 'Show less' : 'Read more'}</Text>
              <Icon name={open ? 'expand_less' : 'expand_more'} size={16} color={colors.primary} />
            </Pressable>
          )}
        </View>
      )}
    </Pressable>
  );
}

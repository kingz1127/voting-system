import React from 'react';
import { View, Text, StyleSheet } from 'react-native';
import { colors, radius, typography } from '../theme';

interface Props {
  party: string;
}

export function PartyBadge({ party }: Props) {
  const p = party.toUpperCase();
  let bg: string = colors.surface;
  let text: string = colors.text;

  if (p.includes('LABOUR') || p.includes('LP')) {
    bg = 'rgba(16, 185, 129, 0.2)';
    text = colors.partyLP;
  } else if (p.includes('ALL PROGRESSIVES') || p.includes('APC')) {
    bg = 'rgba(59, 130, 246, 0.2)';
    text = colors.partyAPC;
  } else if (p.includes('PEOPLES DEMOCRATIC') || p.includes('PDP')) {
    bg = 'rgba(239, 68, 68, 0.2)';
    text = colors.partyPDP;
  } else if (p.includes('NNPP')) {
    bg = 'rgba(139, 92, 246, 0.2)';
    text = colors.partyNNPP;
  }

  return (
    <View style={[styles.badge, { backgroundColor: bg }]}>
      <Text style={[styles.text, { color: text }]}>{party}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  badge: {
    alignSelf: 'flex-start',
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: radius.sm,
  },
  text: {
    fontSize: typography.size['2xs'],
    fontWeight: '800',
    letterSpacing: 0.4,
  },
});
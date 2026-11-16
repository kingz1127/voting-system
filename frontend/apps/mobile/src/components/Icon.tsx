import React from 'react';
import type { StyleProp, TextStyle } from 'react-native';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import { colors } from '../theme';

/**
 * Accepts the Material Symbols names used in the design (snake_case,
 * e.g. "how_to_vote") and maps them to MaterialIcons (kebab-case).
 * Swap this one file if you change icon libraries.
 */
export function Icon({
  name,
  size = 20,
  color = colors.text,
  style,
}: {
  name: string;
  size?: number;
  color?: string;
  style?: StyleProp<TextStyle>;
}) {
  return (
    <MaterialIcons name={name.replace(/_/g, '-')} size={size} color={color} style={style} />
  );
}

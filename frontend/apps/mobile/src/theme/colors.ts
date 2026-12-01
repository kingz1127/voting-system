/**
 * Dark emerald/gold palette taken from the VoteNaija design screens.
 * All existing token names are kept so untouched screens keep compiling
 * (they simply render dark until their batch is restyled).
 */
export const colors = {
  primary: '#70DB9D',
  primaryContainer: '#008751',
  primaryPressed: '#4EDEA3',
  primaryDisabled: '#2E5A44',
  primarySubtle: 'rgba(0,135,81,0.20)',
  secondary: '#E9C349',
  secondaryContainer: '#AF8D11',
  tertiary: '#4EDEA3',
  tertiaryContainer: '#00865C',

  background: '#0D1513',
  surface: '#151D1B',
  surfaceRaised: '#19211F',
  surfaceHigh: '#232C29',
  surfaceHighest: '#2E3634',
  surfaceLowest: '#08100E',
  surfaceBright: '#333B38',
  border: '#3E4A41',
  borderStrong: '#879489',

  text: '#DCE4E1',
  textMuted: '#BDCABE',
  textOnPrimary: '#00391F',
  textOnContainer: '#FDFFF9',
  textDisabled: '#879489',

  danger: '#FFB4AB',
  dangerSubtle: 'rgba(147,0,10,0.35)',
  warning: '#E9C349',
  warningSubtle: 'rgba(233,195,73,0.10)',
  success: '#70DB9D',
  successSubtle: 'rgba(112,219,157,0.12)',
  info: '#8DF8B7',
  infoSubtle: 'rgba(141,248,183,0.10)',

  overlay: 'rgba(0,0,0,0.8)',

  // Nigerian political party colors (used by PartyBadge)
  partyAPC: '#3B82F6',    // blue
  partyPDP: '#EF4444',    // red
  partyLP: '#10B981',     // green
  partyNNPP: '#8B5CF6',   // purple

  borderEmerald: '#10B981',
} as const;

export type Colors = typeof colors;

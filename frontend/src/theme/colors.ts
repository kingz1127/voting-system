/**
 * Nigerian-inspired palette with WCAG AA contrast verified.
 * Green primary (flag), warm neutrals (avoid cold "surveillance" feel),
 * red reserved for destructive/error states only.
 *
 * Contrast: body text #111827 on #FFFFFF = 17.3:1
 *           muted  #4B5563 on #FFFFFF = 7.5:1  (AA)
 *           primary #0F7A3D on #FFFFFF = 5.2:1 (AA)
 *           primary text on #0F7A3D (#FFFFFF) = 5.2:1 (AA)
 */
export const colors = {
  // Brand
  primary: '#0F7A3D',
  primaryPressed: '#0B5E2E',
  primaryDisabled: '#94BFA6',
  primarySubtle: '#E7F3EC',

  // Neutrals
  background: '#FFFFFF',
  surface: '#F9FAFB',
  surfaceRaised: '#FFFFFF',
  border: '#E5E7EB',
  borderStrong: '#9CA3AF',

  // Text
  text: '#111827',
  textMuted: '#4B5563',
  textOnPrimary: '#FFFFFF',
  textDisabled: '#9CA3AF',

  // Semantic
  danger: '#B91C1C',
  dangerSubtle: '#FEF2F2',
  warning: '#B45309',
  warningSubtle: '#FFFBEB',
  success: '#15803D',
  successSubtle: '#F0FDF4',
  info: '#1D4ED8',
  infoSubtle: '#EFF6FF',

  // Overlay
  overlay: 'rgba(17, 24, 39, 0.5)',
} as const;

export type Colors = typeof colors;
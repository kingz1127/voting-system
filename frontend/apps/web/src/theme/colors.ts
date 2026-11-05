/**
 * Dynamic palette that automatically respects light / dark mode.
 * Resolves to CSS variables so inline style={{ color: colors.text }}
 * switches from dark gray in light mode to white/light gray in dark mode.
 */
export const colors = {
  // Brand
  primary: '#0F7A3D',
  primaryPressed: '#0B5E2E',
  primaryDisabled: '#94BFA6',
  primarySubtle: 'var(--color-primary-subtle, #E7F3EC)',

  // Neutrals - dynamically change based on .dark class
  background: 'var(--color-background, #FFFFFF)',
  surface: 'var(--color-surface, #F9FAFB)',
  surfaceRaised: 'var(--color-surface-raised, #FFFFFF)',
  border: 'var(--color-border, #E5E7EB)',
  borderStrong: 'var(--color-border-strong, #9CA3AF)',

  // Text - dynamically changes in dark mode so text never goes invisible
  text: 'var(--color-text, #111827)',
  textMuted: 'var(--color-text-muted, #4B5563)',
  textOnPrimary: '#FFFFFF',
  textDisabled: '#9CA3AF',

  // Semantic
  danger: '#B91C1C',
  dangerSubtle: 'var(--color-danger-subtle, #FEF2F2)',
  warning: '#B45309',
  warningSubtle: 'var(--color-warning-subtle, #FFFBEB)',
  success: '#15803D',
  successSubtle: 'var(--color-success-subtle, #F0FDF4)',
  info: '#1D4ED8',
  infoSubtle: 'var(--color-info-subtle, #EFF6FF)',

  overlay: 'rgba(17, 24, 39, 0.5)',
} as const;

export type Colors = typeof colors;
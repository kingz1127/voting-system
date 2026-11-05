/**
 * Unified typography scale based on a 1.25 modular ratio.
 * All sizes use Inter/system-ui to match Tailwind universally.
 */
export const typography = {
  fontFamily: {
    regular: "'Inter', system-ui, -apple-system, sans-serif",
    medium: "'Inter', system-ui, -apple-system, sans-serif",
    bold: "'Inter', system-ui, -apple-system, sans-serif",
  },
  size: {
    xs: 12,
    sm: 14,
    md: 16,
    lg: 18,
    xl: 22,
    '2xl': 28,
    '3xl': 34,
  },
  lineHeight: {
    xs: 16,
    sm: 20,
    md: 24,
    lg: 26,
    xl: 30,
    '2xl': 36,
    '3xl': 42,
  },
  weight: {
    regular: '400',
    medium: '500',
    semibold: '600',
    bold: '700',
  },
} as const;
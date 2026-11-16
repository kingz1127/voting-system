// /**
//  * Scale based on a 1.25 modular ratio from 16px base.
//  * All sizes respect the user's system font scale on mobile
//  * (React Native `allowFontScaling` defaults to true — do not disable).
//  */
// export const typography = {
//   fontFamily: {
//     regular: 'System',
//     medium: 'System',
//     bold: 'System',
//   },
//   size: {
//     xs: 12,
//     sm: 14,
//     md: 16,
//     lg: 18,
//     xl: 22,
//     '2xl': 28,
//     '3xl': 34,
//   },
//   lineHeight: {
//     xs: 16,
//     sm: 20,
//     md: 24,
//     lg: 26,
//     xl: 30,
//     '2xl': 36,
//     '3xl': 42,
//   },
//   weight: {
//     regular: '400',
//     medium: '500',
//     semibold: '600',
//     bold: '700',
//   },
// } as const;

/**
 * Scale based on a 1.25 modular ratio from 15px base.
 * All sizes respect the user's system font scale on mobile.
 * Font family names reflect `Plus Jakarta Sans` / `Inter` loaded by the
 * app entry (see fonts setup — if you're using System fallbacks today,
 * these stay `System` until you register the fonts).
 */
export const typography = {
  fontFamily: {
    regular: 'System',
    medium: 'System',
    semibold: 'System',
    bold: 'System',
    extrabold: 'System',
    mono: 'System',
  },
  size: {
    '2xs': 10,
    xs: 12,
    sm: 14,
    md: 15,
    lg: 18,
    xl: 22,
    '2xl': 28,
    '3xl': 34,
    '4xl': 40,
  },
  lineHeight: {
    '2xs': 14,
    xs: 16,
    sm: 20,
    md: 22,
    lg: 26,
    xl: 30,
    '2xl': 36,
    '3xl': 42,
    '4xl': 48,
  },
  weight: {
    regular: '400',
    medium: '500',
    semibold: '600',
    bold: '700',
    extrabold: '800',
  },
} as const;

export type Typography = typeof typography;
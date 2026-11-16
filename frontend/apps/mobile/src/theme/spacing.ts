// /** 4px base grid */
// export const spacing = {
//   '0': 0,
//   '0.5': 2,
//   '1': 4,
//   '1.5': 6,
//   '2': 8,
//   '3': 12,
//   '4': 16,
//   '5': 20,
//   '6': 24,
//   '8': 32,
//   '10': 40,
//   '12': 48,
//   '16': 64,
// } as const;
//
// export const radius = {
//   sm: 6,
//   md: 10,
//   lg: 14,
//   pill: 999,
// } as const;
//
// /** Minimum touch target per WCAG 2.5.5 / Apple HIG */
// export const hitSlop = { top: 8, bottom: 8, left: 8, right: 8 } as const;
// export const minTouchTarget = 44;


/** 4px base grid. Keys as strings for `spacing['4']` compatibility. */
export const spacing = {
  '0': 0,
  '0.5': 2,
  '1': 4,
  '1.5': 6,
  '2': 8,
  '3': 12,
  '4': 16,
  '5': 20,
  '6': 24,
  '8': 32,
  '10': 40,
  '12': 48,
  '16': 64,
} as const;

/** Balanced 8px base curvature — tactile but institutional. */
export const radius = {
  sm: 6,
  md: 10,
  lg: 14,
  xl: 22,
  pill: 999,
} as const;

/** Minimum touch target per WCAG 2.5.5 / Apple HIG. */
export const hitSlop = { top: 8, bottom: 8, left: 8, right: 8 } as const;
export const minTouchTarget = 44;

export type SpacingToken = keyof typeof spacing;
export type RadiusToken = keyof typeof radius;
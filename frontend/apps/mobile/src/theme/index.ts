// import { colors } from './colors';
// import { typography } from './typography';
// import { spacing, radius, hitSlop, minTouchTarget } from './spacing';
//
// export const theme = { colors, typography, spacing, radius, hitSlop, minTouchTarget } as const;
// export { colors, typography, spacing, radius, hitSlop, minTouchTarget };
// export type Theme = typeof theme;


// src/theme/index.ts — replace entirely
export { colors } from './colors';
export { radius, spacing, hitSlop, minTouchTarget } from './spacing';
export { typography } from './typography';

import { colors } from './colors';
import { radius, spacing, hitSlop, minTouchTarget } from './spacing';
import { typography } from './typography';
export const theme = { colors, typography, spacing, radius, hitSlop, minTouchTarget } as const;
export type Theme = typeof theme;
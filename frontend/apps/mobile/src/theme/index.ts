import { colors } from './colors';
import { typography } from './typography';
import { spacing, radius, hitSlop, minTouchTarget } from './spacing';

export const theme = { colors, typography, spacing, radius, hitSlop, minTouchTarget } as const;
export { colors, typography, spacing, radius, hitSlop, minTouchTarget };
export type Theme = typeof theme;
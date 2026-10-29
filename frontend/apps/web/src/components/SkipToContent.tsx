
import { colors, radius, spacing, typography } from '../../../../src/theme';

/**
 * Standard "Skip to content" link. Visible only on keyboard focus —
 * invisible to mouse users and screen readers until a keyboard user
 * tabs from the address bar.
 *
 * WCAG 2.4.1 (Bypass Blocks) — Level A. Every page in the app has a
 * `<main id="main">` so this link has a real destination.
 *
 * Rendered once in App.tsx, above the Routes, so it's present on
 * every page automatically.
 */
export function SkipToContent() {
  return (
    <a
      href="#main"
      style={{
        position: 'absolute',
        left: -9999,
        top: 0,
        zIndex: 100,
      }}
      onFocus={(e) => {
        e.currentTarget.style.left = '8px';
        e.currentTarget.style.top = '8px';
      }}
      onBlur={(e) => {
        e.currentTarget.style.left = '-9999px';
      }}
    >
      <span
        style={{
          display: 'inline-block',
          padding: `${spacing[2]}px ${spacing[4]}px`,
          background: colors.primary,
          color: colors.textOnPrimary,
          borderRadius: radius.md,
          fontWeight: typography.weight.semibold,
          fontFamily: typography.fontFamily.regular,
          fontSize: typography.size.md,
          textDecoration: 'none',
        }}
      >
        Skip to content
      </span>
    </a>
  );
}
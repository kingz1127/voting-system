import { forwardRef, type ButtonHTMLAttributes } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import { colors, radius, spacing, typography } from '../../../../src/theme';

type Variant = 'primary' | 'secondary' | 'danger';

interface ButtonProps
  extends Omit<
    ButtonHTMLAttributes<HTMLButtonElement>,
    'onAnimationStart' | 'onDragStart' | 'onDragEnd' | 'onDrag'
  > {
  variant?: Variant;
  loading?: boolean;
  fullWidth?: boolean;
}

const bg: Record<Variant, string> = {
  primary: colors.primary,
  secondary: colors.surface,
  danger: colors.danger,
};
const fg: Record<Variant, string> = {
  primary: colors.textOnPrimary,
  secondary: colors.text,
  danger: colors.textOnPrimary,
};

export const Button = forwardRef<HTMLButtonElement, ButtonProps>(
  (
    { variant = 'primary', loading, disabled, fullWidth, children, style, ...rest },
    ref,
  ) => {
    const reduce = useReducedMotion();
    const isDisabled = disabled || loading;

    return (
      <motion.button
        ref={ref}
        type={rest.type ?? 'button'}
        whileHover={!reduce && !isDisabled ? { scale: 1.02 } : undefined}
        whileTap={!reduce && !isDisabled ? { scale: 0.98 } : undefined}
        transition={{ duration: 0.1 }}
        disabled={isDisabled}
        aria-busy={loading || undefined}
        aria-disabled={isDisabled || undefined}
                style={{
          background: isDisabled ? colors.primaryDisabled : bg[variant],
          color: fg[variant],
          border: variant === 'secondary' ? `1px solid ${colors.border}` : 'none',
          borderRadius: radius.md,
          padding: `${spacing[3]}px ${spacing[5]}px`,
          minHeight: 44,
          fontFamily: typography.fontFamily.medium,
          fontSize: typography.size.md,
          fontWeight: typography.weight.semibold,
          width: fullWidth ? '100%' : undefined,
          cursor: isDisabled ? 'not-allowed' : 'pointer',
          display: 'inline-flex',
          alignItems: 'center',
          justifyContent: 'center',
          gap: spacing[2],
          // WCAG 2.4.7 (Focus Visible): explicit focus ring.
          // We use outline (not box-shadow) so it renders outside the
          // border-radius correctly and doesn't get clipped.
          outlineColor: colors.primary,
          outlineWidth: 2,
          outlineStyle: 'solid',
          outlineOffset: 2,
          ...style,
        }}
        onFocus={(e) => {
          // Ensure the outline is visible on keyboard focus only — mouse
          // clicks do not warrant a ring, matching platform conventions.
          if (e.currentTarget.matches(':focus-visible')) {
            e.currentTarget.style.outlineColor = colors.primary;
          }
        }}
        {...rest}
      >
        {loading && (
          <span
            aria-hidden
            style={{
              width: 16,
              height: 16,
              border: `2px solid ${fg[variant]}`,
              borderTopColor: 'transparent',
              borderRadius: '50%',
              animation: reduce ? 'none' : 'nv-spin 0.7s linear infinite',
            }}
          />
        )}
        {children}
        <style>{`@keyframes nv-spin { to { transform: rotate(360deg); } }`}</style>
      </motion.button>
    );
  },
);
Button.displayName = 'Button';
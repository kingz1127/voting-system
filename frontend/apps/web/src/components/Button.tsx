import { forwardRef, type ButtonHTMLAttributes } from 'react';
import { motion, useReducedMotion } from 'framer-motion';

type Variant = 'primary' | 'secondary' | 'danger';

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: Variant;
  loading?: boolean;
  fullWidth?: boolean;
}

const variantClass: Record<Variant, string> = {
  primary: 'btn-primary',
  secondary: 'btn-secondary',
  danger: 'btn-danger',
};

export const Button = forwardRef<HTMLButtonElement, ButtonProps>(
  (
    { variant = 'primary', loading, disabled, fullWidth, className = '', children, ...rest },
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
        className={`${variantClass[variant]} ${fullWidth ? 'btn-full' : ''} ${className}`}
        {...(rest as any)}
      >
        {loading && (
          <span
            aria-hidden
            className="h-4 w-4 rounded-full border-2 border-current border-t-transparent animate-spin"
          />
        )}
        {children}
      </motion.button>
    );
  },
);
Button.displayName = 'Button';
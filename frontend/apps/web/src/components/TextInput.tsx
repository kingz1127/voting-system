import { forwardRef, useId, type InputHTMLAttributes } from 'react';
import { colors, radius, spacing, typography } from '../../../../src/theme';

interface TextInputProps extends InputHTMLAttributes<HTMLInputElement> {
  label: string;
  error?: string;
  hint?: string;
}

export const TextInput = forwardRef<HTMLInputElement, TextInputProps>(
  ({ label, error, hint, id, style, ...rest }, ref) => {
    const autoId = useId();
    const inputId = id ?? autoId;
    const errorId = `${inputId}-error`;
    const hintId = `${inputId}-hint`;

    const describedBy = [error ? errorId : null, hint ? hintId : null]
      .filter(Boolean)
      .join(' ') || undefined;

    return (
      <div style={{ display: 'flex', flexDirection: 'column', gap: spacing[1] }}>
        <label
          htmlFor={inputId}
          style={{
            fontSize: typography.size.sm,
            fontWeight: typography.weight.medium,
            color: colors.text,
          }}
        >
          {label}
        </label>
        <input
          ref={ref}
          id={inputId}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          style={{
            minHeight: 44,
            padding: `${spacing[2]}px ${spacing[3]}px`,
            borderRadius: radius.md,
            border: `1px solid ${error ? colors.danger : colors.border}`,
            fontSize: typography.size.md,
            fontFamily: typography.fontFamily.regular,
            color: colors.text,
            background: colors.surfaceRaised,
            outlineColor: colors.primary,
            ...style,
          }}
          {...rest}
        />
        {hint && !error && (
          <span id={hintId} style={{ fontSize: typography.size.xs, color: colors.textMuted }}>
            {hint}
          </span>
        )}
        {error && (
          <span
            id={errorId}
            role="alert"
            style={{ fontSize: typography.size.xs, color: colors.danger, fontWeight: 500 }}
          >
            {error}
          </span>
        )}
      </div>
    );
  },
);
TextInput.displayName = 'TextInput';
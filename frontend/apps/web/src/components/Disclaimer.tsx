import { colors, spacing, typography } from '../../../../src/theme';
import { config } from '../constants/config';

export function Disclaimer({ compact = false }: { compact?: boolean }) {
  return (
    <div
      role="note"
      aria-label="Project disclaimer"
      style={{
        background: colors.warningSubtle,
        border: `1px solid ${colors.warning}`,
        color: colors.text,
        borderRadius: 10,
        padding: compact ? spacing[2] : spacing[3],
        fontSize: compact ? typography.size.xs : typography.size.sm,
        lineHeight: typography.lineHeight.sm,
      }}
    >
      <strong>Not an official election platform.</strong> {config.disclaimer}
    </div>
  );
}
import { config } from '../constants/config';

export function Disclaimer({ compact = false }: { compact?: boolean }) {
  return (
    <div
      role="note"
      aria-label="Project disclaimer"
      className={
        compact
          ? 'rounded-md border border-warning bg-warning-subtle p-2 text-xs leading-snug text-text'
          : 'rounded-md border border-warning bg-warning-subtle p-3 text-sm leading-snug text-text'
      }
    >
      <strong className="font-semibold">Not an official election platform.</strong>{' '}
      {config.disclaimer}
    </div>
  );
}
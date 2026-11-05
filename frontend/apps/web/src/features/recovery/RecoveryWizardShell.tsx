import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { config } from '../../constants/config';
import { Disclaimer } from '../../components/Disclaimer';

export type RecoveryStep = 1 | 2 | 3 | 4;

const STEP_LABELS: Record<RecoveryStep, string> = {
  1: 'Email',
  2: 'Verify code',
  3: 'Mobile biometric',
  4: 'Set new password',
};

interface Props {
  step: RecoveryStep;
  title: string;
  intro: string;
  children: ReactNode;
  backTo?: string;
}

export function RecoveryWizardShell({ step, title, intro, children, backTo }: Props) {
  const reduce = useReducedMotion();

  return (
    <motion.main
      id="main"
      initial={reduce ? false : { opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
      className="min-h-screen grid place-items-center p-4 bg-background"
    >
      <div className="w-full max-w-md flex flex-col gap-4">
        <header className="flex flex-col gap-2">
          <p className="m-0 text-primary text-xs uppercase tracking-wider font-semibold">
            Account recovery · Step {step} of 4
          </p>
          <ol
            aria-label="Recovery steps"
            className="m-0 p-0 list-none flex items-center gap-2"
          >
            {([1, 2, 3, 4] as RecoveryStep[]).map((n) => {
              const done = n < step;
              const current = n === step;
              return (
                <li key={n} className="flex items-center gap-2">
                  <span
                    aria-current={current ? 'step' : undefined}
                    className={
                      'inline-flex h-6 w-6 items-center justify-center rounded-pill text-xs font-semibold ' +
                      (done
                        ? 'bg-primary text-text-on-primary'
                        : current
                          ? 'bg-primary-subtle text-primary'
                          : 'bg-surface text-text-disabled border border-border')
                    }
                  >
                    {done ? '✓' : n}
                  </span>
                  <span className="sr-only">{STEP_LABELS[n]}</span>
                </li>
              );
            })}
          </ol>
          <h1 className="m-0 text-3xl font-bold">{title}</h1>
          <p className="mt-1 text-sm text-text-muted">{intro}</p>
        </header>

        <Disclaimer compact />

        {children}

        <div className="text-center text-xs text-text-muted flex flex-col gap-1">
          {backTo && (
            <p className="m-0">
              <Link to={backTo} className="text-primary">
                ← Back
              </Link>
            </p>
          )}
          <p className="m-0">
            Need help? Email{' '}
            <a href={`mailto:${config.supportEmail}`} className="text-primary">
              {config.supportEmail}
            </a>
            .
          </p>
        </div>
      </div>
    </motion.main>
  );
}
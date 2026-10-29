import { Link } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { Disclaimer } from '../components/Disclaimer';
import { Button } from '../components/Button';
import { colors, spacing, typography } from '../../../../src/theme';
import { config } from '../constants/config';

const steps = [
  {
    title: 'Register your identity',
    body: 'Create an App Identity Number with a live selfie. This is a project-issued identifier — not a NIN.',
  },
  {
    title: 'Verify with Support',
    body: 'A human reviewer confirms your details. Facial comparison is a human check in this demo.',
  },
  {
    title: 'Vote once per office',
    body: 'Your ballot only shows races in your registered jurisdiction. One accepted vote per office.',
  },
  {
    title: 'Watch aggregate results',
    body: 'Public dashboards show aggregate counts only — never individual votes.',
  },
];

export function LandingPage() {
  const reduce = useReducedMotion();
  const fade = (delay: number) =>
    reduce
      ? {}
      : {
          initial: { opacity: 0, y: 12 },
          animate: { opacity: 1, y: 0 },
          transition: { duration: 0.35, delay, ease: [0.22, 1, 0.36, 1] },
        };

  return (
    <main id="main"
      style={{
        fontFamily: typography.fontFamily.regular,
        color: colors.text,
        background: colors.background,
      }}
    >
      <section
        style={{
          maxWidth: 960,
          margin: '0 auto',
          padding: `${spacing[16]}px ${spacing[4]}px ${spacing[10]}px`,
        }}
      >
        <motion.div {...fade(0)}>
          <p
            style={{
              margin: 0,
              color: colors.primary,
              fontWeight: 600,
              letterSpacing: 0.5,
              textTransform: 'uppercase',
              fontSize: typography.size.xs,
            }}
          >
            Personal project · Simulation
          </p>
          <h1
            style={{
              fontSize: typography.size['3xl'],
              lineHeight: typography.lineHeight['3xl'],
              margin: `${spacing[3]}px 0`,
              maxWidth: 720,
            }}
          >
            {config.appName}
          </h1>
          <p
            style={{
              fontSize: typography.size.lg,
              color: colors.textMuted,
              maxWidth: 640,
              margin: 0,
            }}
          >
            A learning and portfolio project modelling Nigerian election structures —
            Presidential, Governor, Senate, House of Representatives, Chairman, and
            Councillor — with verifiable vote handling and privacy-preserving live results.
          </p>
        </motion.div>

        <motion.div {...fade(0.1)} style={{ marginTop: spacing[6] }}>
          <Disclaimer />
        </motion.div>

        <motion.div
          {...fade(0.2)}
          style={{
            marginTop: spacing[8],
            display: 'flex',
            flexWrap: 'wrap',
            gap: spacing[3],
            alignItems: 'center',
          }}
        >
          <Link to="/login" style={{ textDecoration: 'none' }}>
            <Button>Sign in</Button>
          </Link>

          <Button
            variant="secondary"
            disabled
            aria-disabled="true"
            title="Live results arrive in Phase 4"
          >
            View live results (coming soon)
          </Button>

          <Link to="/lookup" style={{ textDecoration: 'none' }}>
  <Button variant="secondary">Check voter status</Button>
</Link>

        </motion.div>
      </section>

      <section
        style={{
          background: colors.surface,
          padding: `${spacing[12]}px ${spacing[4]}px`,
        }}
      >
        <div style={{ maxWidth: 960, margin: '0 auto' }}>
          <h2 style={{ fontSize: typography.size['2xl'], margin: 0 }}>How it works</h2>
          <p style={{ color: colors.textMuted, marginTop: spacing[2], maxWidth: 640 }}>
            Four steps from identity registration to aggregate results.
          </p>
          <ol
            style={{
              listStyle: 'none',
              padding: 0,
              margin: `${spacing[6]}px 0 0`,
              display: 'grid',
              gap: spacing[4],
              gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
            }}
          >
            {steps.map((s, i) => (
              <motion.li
                key={s.title}
                {...fade(0.1 + i * 0.05)}
                style={{
                  background: colors.surfaceRaised,
                  border: `1px solid ${colors.border}`,
                  borderRadius: 14,
                  padding: spacing[4],
                }}
              >
                <div
                  aria-hidden
                  style={{
                    width: 32,
                    height: 32,
                    borderRadius: 999,
                    display: 'grid',
                    placeItems: 'center',
                    background: colors.primarySubtle,
                    color: colors.primary,
                    fontWeight: 700,
                    marginBottom: spacing[2],
                  }}
                >
                  {i + 1}
                </div>
                <h3 style={{ margin: 0, fontSize: typography.size.lg }}>{s.title}</h3>
                <p
                  style={{
                    marginTop: spacing[1],
                    color: colors.textMuted,
                    fontSize: typography.size.sm,
                  }}
                >
                  {s.body}
                </p>
              </motion.li>
            ))}
          </ol>
        </div>
      </section>

      <footer
        style={{
          padding: `${spacing[6]}px ${spacing[4]}px`,
          maxWidth: 960,
          margin: '0 auto',
          display: 'flex',
          flexDirection: 'column',
          gap: spacing[3],
        }}
      >
        <Disclaimer />
        <p
          style={{
            fontSize: typography.size.xs,
            color: colors.textMuted,
            margin: 0,
            lineHeight: typography.lineHeight.sm,
          }}
        >
          This is a personal, non-official election-system simulation for learning and
          portfolio demonstration. It is not an INEC system and should not be used to
          conduct official Nigerian elections or other high-stakes elections without
          substantial independent security, privacy, legal, operational, and
          electoral-integrity review.
        </p>
        <p style={{ fontSize: typography.size.xs, color: colors.textMuted, margin: 0 }}>
          Questions? Contact{' '}
          <a href={`mailto:${config.supportEmail}`} style={{ color: colors.primary }}>
            {config.supportEmail}
          </a>
          .
        </p>
      </footer>
    </main>
  );
}
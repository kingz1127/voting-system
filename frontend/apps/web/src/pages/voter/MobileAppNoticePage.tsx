import { Link } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { Disclaimer } from '../../components/Disclaimer';
import { InstallBanner } from '../../components/InstallBanner';
import { colors, spacing, typography } from '../../theme';

type Mode = 'register' | 'vote';

export function MobileAppNoticePage({ mode }: { mode: Mode }) {
  const reduce = useReducedMotion();

  const header =
    mode === 'register'
      ? {
          eyebrow: 'Voter Identity Registration',
          title: 'Apply for an App Identity Number',
          body:
            'Registration happens inside the mobile app so we can capture your identity selfie and secure your device. The AIN you receive is project-issued and not an official Nigerian NIN.',
        }
      : {
          eyebrow: 'Voting',
          title: 'Cast your ballot in the mobile app',
          body:
            'Voting is only available in the mobile app. It verifies your location, encrypts your selection, and issues a receipt you can audit later.',
        };

  return (
    <motion.main
      id="main"
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      style={{
        maxWidth: 640,
        margin: '0 auto',
        padding: spacing[6],
        fontFamily: typography.fontFamily.regular,
        color: colors.text,
      }}
    >
      <header style={{ marginBottom: spacing[4] }}>
        <p style={{ margin: 0, color: colors.primary, fontSize: typography.size.xs, fontWeight: 600, textTransform: 'uppercase', letterSpacing: 0.5 }}>
          {header.eyebrow}
        </p>
        <h1 style={{ margin: 0, fontSize: typography.size['2xl'] }}>{header.title}</h1>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
          {header.body}
        </p>
      </header>

      <Disclaimer compact />

      <InstallBanner />

      <footer style={{ marginTop: spacing[6], textAlign: 'center', fontSize: typography.size.sm, color: colors.textMuted }}>
        Already have your Voter ID? <Link to="/login" style={{ color: colors.primary, fontWeight: 600 }}>Sign in</Link>
      </footer>
    </motion.main>
  );
}
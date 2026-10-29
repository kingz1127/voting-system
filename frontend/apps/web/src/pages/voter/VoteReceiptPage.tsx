import { Link, useSearchParams } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { Disclaimer } from '../../components/Disclaimer';
import { config } from '../../constants/config';
import { colors, radius, spacing, typography } from '../../../../../src/theme';

/**
 * Vote receipt.
 *
 * Per Master Frontend Prompt §4: shows a confirmation number, and
 * DELIBERATELY does not show the candidate, office, or party. The
 * receipt is proof that "a vote was accepted" — nothing more. This
 * matches the backend's POST /votes response shape (`ballotToken` +
 * `acceptedAt`) and prevents the receipt from being a privacy leak on a
 * shared device.
 *
 * There is no GET /votes/{token} endpoint to look up past receipts —
 * that's a backend gap (a "verify your vote" feature would need it).
 * Flagged in docs/frontend-guide.md.
 */
export function VoteReceiptPage() {
  const reduce = useReducedMotion();
  const [params] = useSearchParams();

  const token = params.get('token') ?? '';
  const acceptedAt = params.get('acceptedAt') ?? '';

  if (!token) {
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>No receipt</h1>
        <p style={{ color: colors.textMuted }}>
          This page should be reached after casting a vote. If you just voted,
          check your ballot page to confirm the vote was recorded.
        </p>
        <Link to="/voter/ballot" style={{ color: colors.primary }}>
          ← Back to ballot
        </Link>
      </main>
    );
  }

  return (
    <motion.main
      initial={reduce ? false : { opacity: 0, scale: 0.98 }}
      animate={{ opacity: 1, scale: 1 }}
      transition={{ duration: 0.25 }}
      style={shellStyle}
    >
      <div
        aria-hidden
        style={{
          width: 56,
          height: 56,
          borderRadius: 999,
          background: colors.successSubtle,
          color: colors.success,
          display: 'grid',
          placeItems: 'center',
          fontSize: 28,
          fontWeight: 700,
          marginBottom: spacing[3],
        }}
      >
        ✓
      </div>

      <h1 style={h1Style}>Your vote was recorded</h1>
      <p style={{ color: colors.textMuted, fontSize: typography.size.sm, marginTop: spacing[1] }}>
        Thank you for voting.
      </p>

      <section
        aria-labelledby="receipt-token"
        style={{
          marginTop: spacing[5],
          border: `1px solid ${colors.border}`,
          borderRadius: radius.md,
          background: colors.surfaceRaised,
          padding: spacing[4],
        }}
      >
        <p
          id="receipt-token"
          style={{
            margin: 0,
            fontSize: typography.size.xs,
            color: colors.textMuted,
            textTransform: 'uppercase',
            letterSpacing: 0.5,
          }}
        >
          Confirmation number
        </p>
        <p
          style={{
            margin: `${spacing[2]}px 0 0`,
            fontFamily: 'monospace',
            fontSize: typography.size.lg,
            wordBreak: 'break-all',
          }}
        >
          {token}
        </p>
        {acceptedAt && (
          <>
            <p
              style={{
                margin: `${spacing[3]}px 0 0`,
                fontSize: typography.size.xs,
                color: colors.textMuted,
                textTransform: 'uppercase',
                letterSpacing: 0.5,
              }}
            >
              Recorded at
            </p>
            <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.sm }}>
              {formatDate(acceptedAt)}
            </p>
          </>
        )}
      </section>

      <div
        role="note"
        style={{
          marginTop: spacing[4],
          padding: spacing[3],
          background: colors.infoSubtle,
          border: `1px solid ${colors.info}`,
          borderRadius: radius.md,
          fontSize: typography.size.sm,
          color: colors.text,
        }}
      >
        <strong>Your receipt does not show your choice.</strong> This is
        deliberate — the receipt confirms your vote was accepted without
        revealing who you voted for. Keep the confirmation number if you
        need to contact support.
      </div>

      <Disclaimer compact />

      <div style={{ marginTop: spacing[5], display: 'flex', gap: spacing[2], flexWrap: 'wrap' }}>
        <Link
          to="/voter/ballot"
          style={{
            display: 'inline-block',
            padding: `${spacing[2]}px ${spacing[4]}px`,
            borderRadius: radius.md,
            background: colors.primary,
            color: colors.textOnPrimary,
            textDecoration: 'none',
            fontWeight: 600,
          }}
        >
          Back to ballot
        </Link>
        <Link
          to="/dashboard"
          style={{
            display: 'inline-block',
            padding: `${spacing[2]}px ${spacing[4]}px`,
            borderRadius: radius.md,
            border: `1px solid ${colors.border}`,
            color: colors.text,
            textDecoration: 'none',
            fontWeight: 600,
          }}
        >
          Go to dashboard
        </Link>
      </div>

      <p style={{ marginTop: spacing[4], fontSize: typography.size.xs, color: colors.textMuted }}>
        Something wrong? Contact {config.supportEmail} with your confirmation
        number.
      </p>
    </motion.main>
  );
}

function formatDate(iso: string): string {
  try {
    return new Date(iso).toLocaleString();
  } catch {
    return iso;
  }
}

const shellStyle: React.CSSProperties = {
  maxWidth: 640,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};

const h1Style: React.CSSProperties = {
  margin: 0,
  fontSize: typography.size['2xl'],
};
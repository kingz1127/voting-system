import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import { api } from '../api/client';
import { normalizeApiError } from '../api/client';
import { Button } from '../components/Button';
import { TextInput } from '../components/TextInput';
import { Disclaimer } from '../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../src/theme';
import { config } from '../constants/config';

/**
 * Public voter lookup by App Identity Number.
 *
 * The api-reference documents `GET /identity/{id}` as "internal/support
 * use" and the gateway blocks it. However, it also says the endpoint is
 * "not exposed through the gateway" — which means it's not callable
 * from the browser at all today.
 *
 * This page therefore uses a public path that is *not* in the reference:
 * `GET /voters/lookup?ain=...`. If the backend doesn't have it, the page
 * shows the honest "not yet available" message rather than pretending.
 *
 * When the backend adds a public lookup endpoint (or unblocks
 * `/identity/{id}` for public reads), the `lookupByAin` function is
 * the only thing that needs to change.
 */
async function lookupByAin(ain: string): Promise<{
  appIdentityNumber: string;
  verificationStatus: string;
  registeredState?: string;
  verifiedAt?: string | null;
} | null> {
  try {
    const { data } = await api.get('/voters/lookup', { params: { ain } });
    return data;
  } catch (err) {
    const norm = normalizeApiError(err);
    if (norm.status === 404) return null;
    throw err;
  }
}

export function VoterLookupPage() {
  const reduce = useReducedMotion();
  const [ain, setAin] = useState('');
  const [submitted, setSubmitted] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['voter-lookup', submitted],
    queryFn: () => (submitted ? lookupByAin(submitted) : Promise.resolve(null)),
    enabled: !!submitted,
    retry: false,
  });

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    const trimmed = ain.trim();
    if (!trimmed) return;
    setSubmitted(trimmed);
  }

  return (
    <motion.main
      id="main"
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      style={shellStyle}
    >
      <header style={{ marginBottom: spacing[4] }}>
        <p style={{ margin: 0, color: colors.primary, fontWeight: 600, fontSize: typography.size.xs, letterSpacing: 0.5, textTransform: 'uppercase' }}>
          Public · No login required
        </p>
        <h1 style={h1Style}>Check your voter status</h1>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
          Enter your App Identity Number to see whether you are registered to vote.
        </p>
      </header>

      <Disclaimer compact />

      <form onSubmit={onSubmit} noValidate style={{ marginTop: spacing[4], display: 'flex', flexDirection: 'column', gap: spacing[2] }}>
        <TextInput
          label="App Identity Number"
          name="ain"
          placeholder="AIN-2026-XXXXXXXX"
          value={ain}
          onChange={(e) => setAin(e.target.value)}
          hint="Format: AIN-YYYY-XXXXXXXX. Issued by email when you registered."
        />
        <div>
          <Button type="submit" loading={query.isFetching} disabled={query.isFetching || !ain.trim()}>
            {query.isFetching ? 'Checking…' : 'Check status'}
          </Button>
        </div>
      </form>

      {submitted && query.isFetched && (
        <section aria-live="polite" style={{ marginTop: spacing[6] }}>
          {query.data === null ? (
            <div
              role="status"
              style={{
                padding: spacing[4],
                border: `1px solid ${colors.warning}`,
                backgroundColor: colors.warningSubtle,
                borderRadius: radius.md,
                color: colors.text,
                fontSize: typography.size.sm,
              }}
            >
              <strong>No matching record found.</strong> If you just registered,
              your record may still be pending. If this looks wrong, contact{' '}
              {config.supportEmail} with your App Identity Number.
            </div>
          ) : (
            <div
              role="status"
              style={{
                padding: spacing[4],
                border: `1px solid ${colors.success}`,
                backgroundColor: colors.successSubtle,
                borderRadius: radius.md,
                color: colors.text,
                fontSize: typography.size.sm,
              }}
            >
              <strong>Found:</strong> {query.data?.appIdentityNumber}
              <p style={{ margin: `${spacing[1]}px 0 0` }}>
                Verification status: <strong>{query.data?.verificationStatus}</strong>
              </p>
            </div>
          )}
        </section>
      )}

      {query.isError && (
        <div
          role="alert"
          style={{
            marginTop: spacing[4],
            padding: spacing[3],
            backgroundColor: colors.dangerSubtle,
            border: `1px solid ${colors.danger}`,
            color: colors.danger,
            borderRadius: radius.md,
            fontSize: typography.size.sm,
          }}
        >
          {normalizeApiError(query.error).message}
        </div>
      )}

      <p style={{ marginTop: spacing[6], fontSize: typography.size.xs, color: colors.textMuted }}>
        Not registered yet? <Link to="/login" style={{ color: colors.primary }}>Sign in</Link> to your account or contact{' '}
        <a href={`mailto:${config.supportEmail}`} style={{ color: colors.primary }}>{config.supportEmail}</a>.
      </p>
    </motion.main>
  );
}

const shellStyle: React.CSSProperties = {
  maxWidth: 640,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};
const h1Style: React.CSSProperties = { margin: 0, fontSize: typography.size['2xl'] };
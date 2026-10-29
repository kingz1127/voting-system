import { Component, type ErrorInfo, type ReactNode } from 'react';
import { Button } from './Button';

import { config } from '../constants/config';
import { colors, spacing, radius,  typography  } from '../../../../src/theme';

interface Props {
  children: ReactNode;
}

interface State {
  error: Error | null;
  info: ErrorInfo | null;
}

/**
 * Top-level error boundary. Prevents a render error in any page from
 * blanking the whole app.
 *
 * This does NOT catch:
 *   - errors in event handlers (React limitation)
 *   - errors in async code / promises (React limitation)
 *   - errors in the error boundary itself
 *
 * Those are caught by the API client's normalizer and by try/catch in
 * individual handlers. This boundary is for render-time crashes only.
 *
 * In production, wire `componentDidCatch` to send `error.stack` and
 * `info.componentStack` to your error tracker. Today it logs to
 * console.error — visible in devtools — and shows a recovery UI.
 */
export class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null, info: null };

  static getDerivedStateFromError(error: Error): Partial<State> {
    return { error };
  }

  componentDidCatch(error: Error, info: ErrorInfo): void {
    this.setState({ info });
    // TODO Phase 5: forward to Sentry/LogRocket/whatever.
    // eslint-disable-next-line no-console
    console.error('[ErrorBoundary]', error, info.componentStack);
  }

  private reset = (): void => {
    this.setState({ error: null, info: null });
  };

  render(): ReactNode {
    if (!this.state.error) return this.props.children;

    return (
      <main
        role="alert"
        aria-live="assertive"
        style={{
          minHeight: '100vh',
          display: 'grid',
          placeItems: 'center',
          padding: spacing[6],
          fontFamily: typography.fontFamily.regular,
          background: colors.background,
          color: colors.text,
        }}
      >
        <div
          style={{
            maxWidth: 520,
            display: 'flex',
            flexDirection: 'column',
            gap: spacing[3],
          }}
        >
          <h1 style={{ margin: 0, fontSize: typography.size['2xl'] }}>
            Something went wrong
          </h1>
          <p style={{ margin: 0, color: colors.textMuted }}>
            This page hit an unexpected error. You can try reloading, or
            contact support if it keeps happening.
          </p>
          <div
            style={{
              padding: spacing[3],
              background: colors.dangerSubtle,
              border: `1px solid ${colors.danger}`,
              color: colors.danger,
              borderRadius: radius.md,
              fontSize: typography.size.sm,
              fontFamily: 'monospace',
              whiteSpace: 'pre-wrap',
              wordBreak: 'break-word',
            }}
          >
            {this.state.error.message}
          </div>
          <div style={{ display: 'flex', gap: spacing[2], flexWrap: 'wrap' }}>
            <Button onClick={() => window.location.reload()}>Reload page</Button>
            <Button variant="secondary" onClick={this.reset}>
              Try again
            </Button>
            <Button
              variant="secondary"
              onClick={() => {
                window.location.href = '/';
              }}
            >
              Go to home
            </Button>
          </div>
          <p style={{ margin: 0, fontSize: typography.size.xs, color: colors.textMuted }}>
            Support: <a href={`mailto:${config.supportEmail}`} style={{ color: colors.primary }}>{config.supportEmail}</a>
          </p>
        </div>
      </main>
    );
  }
}
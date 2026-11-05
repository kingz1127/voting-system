import { Component, type ErrorInfo, type ReactNode } from 'react';
import { Button } from './Button';
import { config } from '../constants/config';

interface Props {
  children: ReactNode;
}

interface State {
  error: Error | null;
  info: ErrorInfo | null;
}

export class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null, info: null };

  static getDerivedStateFromError(error: Error): Partial<State> {
    return { error };
  }

  componentDidCatch(error: Error, info: ErrorInfo): void {
    this.setState({ info });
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
        className="min-h-screen grid place-items-center p-6 bg-background text-text"
      >
        <div className="max-w-lg flex flex-col gap-3">
          <h1 className="m-0 text-3xl font-bold">Something went wrong</h1>
          <p className="m-0 text-text-muted">
            This page hit an unexpected error. You can try reloading, or
            contact support if it keeps happening.
          </p>
          <div className="rounded-md border border-danger bg-danger-subtle p-3 text-sm text-danger font-mono whitespace-pre-wrap break-words">
            {this.state.error.message}
          </div>
          <div className="flex gap-2 flex-wrap">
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
          <p className="m-0 text-xs text-text-muted">
            Support:{' '}
            <a href={`mailto:${config.supportEmail}`} className="text-primary">
              {config.supportEmail}
            </a>
          </p>
        </div>
      </main>
    );
  }
}
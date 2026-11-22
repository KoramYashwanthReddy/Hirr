import React, { Component, ErrorInfo, ReactNode } from 'react';
import { reportClientError } from '../api/errors.api';
import { ERROR_CONFIGS } from '../data/errors.data';
import { ErrorCard } from './ErrorCard';
import { ErrorHeader } from './ErrorHeader';
import { ErrorFooter } from './ErrorFooter';
import { errorStyles } from '../styles/errors.styles';

interface ErrorBoundaryProps {
  children: ReactNode;
  fallback?: ReactNode;
}

interface ErrorBoundaryState {
  hasError: boolean;
  error: Error | null;
}

export class ErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  constructor(props: ErrorBoundaryProps) {
    super(props);
    this.state = { hasError: false, error: null };
  }

  static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return { hasError: true, error };
  }

  componentDidCatch(error: Error, errorInfo: ErrorInfo): void {
    const correlationId = typeof crypto !== 'undefined' && crypto.randomUUID
      ? crypto.randomUUID()
      : `err-${Date.now()}-${Math.random().toString(36).substring(2, 9)}`;

    reportClientError({
      message: error.message,
      pathname: typeof window !== 'undefined' ? window.location.pathname : '',
      correlationId,
      componentStack: errorInfo.componentStack || undefined,
    });
  }

  render(): ReactNode {
    if (this.state.hasError) {
      if (this.props.fallback) {
        return this.props.fallback;
      }

      return (
        <div className={errorStyles.container}>
          <ErrorHeader />
          <main id="main-content" className={errorStyles.main} role="main">
            <ErrorCard config={ERROR_CONFIGS.default} />
          </main>
          <ErrorFooter />
        </div>
      );
    }

    return this.props.children;
  }
}

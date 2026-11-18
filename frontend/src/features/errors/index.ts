// Pages
export { NotFoundPage } from './pages/NotFoundPage';
export { UnauthorizedPage } from './pages/UnauthorizedPage';
export { ForbiddenPage } from './pages/ForbiddenPage';
export { ServerErrorPage } from './pages/ServerErrorPage';
export { BadRequestPage } from './pages/BadRequestPage';
export { RateLimitedPage } from './pages/RateLimitedPage';
export { ServiceUnavailablePage } from './pages/ServiceUnavailablePage';
export { GenericErrorPage } from './pages/GenericErrorPage';

// Components
export { ErrorCard } from './components/ErrorCard';
export { ErrorIconBadge } from './components/ErrorIconBadge';
export { ErrorActions } from './components/ErrorActions';
export { ErrorHeader } from './components/ErrorHeader';
export { ErrorFooter } from './components/ErrorFooter';
export { ErrorBoundary } from './components/ErrorBoundary';

// Sections
export { ErrorViewSection } from './sections/ErrorViewSection';

// Hooks & API
export { useErrorPage } from './hooks/useErrorPage';
export { reportClientError, checkSystemHealth } from './api/errors.api';

// Data & Types & Styles
export { ERROR_CONFIGS } from './data/errors.data';
export { errorStyles } from './styles/errors.styles';
export type {
  ErrorConfig,
  ErrorAction,
  ErrorStatusCode,
  ErrorIconType,
  ClientErrorReport,
} from './types/errors.types';

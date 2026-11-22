export type ErrorStatusCode = 400 | 401 | 403 | 404 | 429 | 500 | 503;

export type ErrorIconType =
  | 'badRequest'
  | 'unauthorized'
  | 'forbidden'
  | 'notFound'
  | 'rateLimit'
  | 'serverError'
  | 'serviceUnavailable'
  | 'generic';

export interface ErrorAction {
  label: string;
  href?: string;
  onClick?: () => void;
  variant?: 'primary' | 'secondary';
  ariaLabel?: string;
}

export interface ErrorBadgeColor {
  bg: string;
  text: string;
  border: string;
}

export interface ErrorConfig {
  statusCode: number | string;
  badgeText: string;
  title: string;
  description: string;
  badgeColor: ErrorBadgeColor;
  iconBgColor: string;
  iconType: ErrorIconType;
  primaryAction: ErrorAction;
  secondaryActions: ErrorAction[];
}

export interface ClientErrorReport {
  message: string;
  pathname: string;
  statusCode?: number;
  correlationId?: string;
  componentStack?: string;
  timestamp?: string;
}

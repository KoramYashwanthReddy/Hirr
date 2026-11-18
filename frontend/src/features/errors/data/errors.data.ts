import { ErrorConfig, ErrorStatusCode } from '../types/errors.types';

export const ERROR_CONFIGS: Record<ErrorStatusCode | 'default', ErrorConfig> = {
  400: {
    statusCode: 400,
    badgeText: 'ERROR 400',
    title: 'Bad Request',
    description:
      'The server could not understand your request due to invalid parameters or malformed data syntax.',
    badgeColor: {
      bg: 'bg-rose-50',
      text: 'text-rose-700',
      border: 'border-rose-200',
    },
    iconBgColor: 'bg-rose-50',
    iconType: 'badRequest',
    primaryAction: { label: 'Return Home', href: '/' },
    secondaryActions: [
      { label: 'Try Again', onClick: () => window.history.back() },
      { label: 'Help Center', href: '/help-center' },
    ],
  },
  401: {
    statusCode: 401,
    badgeText: 'ERROR 401',
    title: 'Unauthorized Access',
    description:
      'Your session has expired or you do not have permission to view this page. Please sign in to your Hyrr account to continue.',
    badgeColor: {
      bg: 'bg-rose-50',
      text: 'text-rose-700',
      border: 'border-rose-200',
    },
    iconBgColor: 'bg-blue-50',
    iconType: 'unauthorized',
    primaryAction: { label: 'Sign In to Workspace', href: '/login' },
    secondaryActions: [
      { label: 'Return Home', href: '/' },
      { label: 'Help Center', href: '/help-center' },
    ],
  },
  403: {
    statusCode: 403,
    badgeText: 'ERROR 403',
    title: 'Access Denied',
    description:
      'You do not have the required enterprise permissions or company authorization to access this workspace resource.',
    badgeColor: {
      bg: 'bg-amber-50',
      text: 'text-amber-700',
      border: 'border-amber-200',
    },
    iconBgColor: 'bg-amber-50',
    iconType: 'forbidden',
    primaryAction: { label: 'Return Home', href: '/' },
    secondaryActions: [
      { label: 'Switch Account', href: '/login' },
      { label: 'Contact Support', href: '/contact' },
    ],
  },
  404: {
    statusCode: 404,
    badgeText: 'ERROR 404',
    title: 'Page Not Found',
    description:
      "We couldn't find the page you're looking for. It might have been moved, deleted, or the URL may be mistyped.",
    badgeColor: {
      bg: 'bg-rose-50',
      text: 'text-rose-700',
      border: 'border-rose-200',
    },
    iconBgColor: 'bg-rose-50',
    iconType: 'notFound',
    primaryAction: { label: 'Return Home', href: '/' },
    secondaryActions: [
      { label: 'Help Center', href: '/help-center' },
      { label: 'System Status', href: '/system-status' },
    ],
  },
  429: {
    statusCode: 429,
    badgeText: 'ERROR 429',
    title: 'Rate Limit Exceeded',
    description:
      'Too many requests were sent in a short period of time. Please wait a few moments before trying again.',
    badgeColor: {
      bg: 'bg-indigo-50',
      text: 'text-indigo-700',
      border: 'border-indigo-200',
    },
    iconBgColor: 'bg-indigo-50',
    iconType: 'rateLimit',
    primaryAction: { label: 'Try Again', onClick: () => window.location.reload() },
    secondaryActions: [
      { label: 'Return Home', href: '/' },
      { label: 'System Status', href: '/system-status' },
    ],
  },
  500: {
    statusCode: 500,
    badgeText: 'ERROR 500',
    title: 'Internal Server Error',
    description:
      'Something unexpected went wrong on our servers. Please try refreshing the page or check our live system status.',
    badgeColor: {
      bg: 'bg-amber-50',
      text: 'text-amber-700',
      border: 'border-amber-200',
    },
    iconBgColor: 'bg-amber-50',
    iconType: 'serverError',
    primaryAction: { label: 'Try Again', onClick: () => window.location.reload() },
    secondaryActions: [
      { label: 'System Status', href: '/system-status' },
      { label: 'Return Home', href: '/' },
    ],
  },
  503: {
    statusCode: 503,
    badgeText: 'ERROR 503',
    title: 'Service Unavailable',
    description:
      'Hyrr is currently undergoing scheduled maintenance or experiencing high traffic. All workspace data remains secure.',
    badgeColor: {
      bg: 'bg-purple-50',
      text: 'text-purple-700',
      border: 'border-purple-200',
    },
    iconBgColor: 'bg-purple-50',
    iconType: 'serviceUnavailable',
    primaryAction: { label: 'Check System Status', href: '/system-status' },
    secondaryActions: [
      { label: 'Try Again', onClick: () => window.location.reload() },
      { label: 'Return Home', href: '/' },
    ],
  },
  default: {
    statusCode: '!',
    badgeText: 'ERROR',
    title: 'Something Went Wrong',
    description:
      'An unexpected application issue occurred while loading this view. You can return home or contact our support team.',
    badgeColor: {
      bg: 'bg-slate-100',
      text: 'text-slate-700',
      border: 'border-slate-300',
    },
    iconBgColor: 'bg-slate-100',
    iconType: 'generic',
    primaryAction: { label: 'Return Home', href: '/' },
    secondaryActions: [
      { label: 'Try Again', onClick: () => window.location.reload() },
      { label: 'Contact Support', href: '/contact' },
    ],
  },
};

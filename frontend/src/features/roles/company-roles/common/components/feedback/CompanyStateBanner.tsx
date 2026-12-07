import React from 'react';
import { AlertCircle, Lock, RefreshCw, Inbox } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';

export interface CompanyStateBannerProps {
  variant: 'loading' | 'empty' | 'error' | 'forbidden';
  title: string;
  message?: string;
  correlationId?: string;
  onRetry?: () => void;
  actionLabel?: string;
  onAction?: () => void;
}

export const CompanyStateBanner: React.FC<CompanyStateBannerProps> = ({
  variant,
  title,
  message,
  correlationId,
  onRetry,
  actionLabel,
  onAction,
}) => {
  if (variant === 'loading') {
    return (
      <div className={companyRoleStyles.card} aria-busy="true" aria-live="polite">
        <div className="animate-pulse space-y-3">
          <div className="h-4 w-40 bg-[#F4F4F5] dark:bg-[#27272A] rounded" />
          <div className="h-3 w-full bg-[#F4F4F5] dark:bg-[#27272A] rounded" />
          <div className="h-3 w-3/4 bg-[#F4F4F5] dark:bg-[#27272A] rounded" />
        </div>
      </div>
    );
  }

  const icon =
    variant === 'forbidden' ? (
      <Lock className="w-5 h-5 text-amber-600" />
    ) : variant === 'error' ? (
      <AlertCircle className="w-5 h-5 text-red-600" />
    ) : (
      <Inbox className="w-5 h-5 text-[#71717A]" />
    );

  return (
    <div className={`${companyRoleStyles.card} text-center py-8`} role={variant === 'error' ? 'alert' : 'status'}>
      <div className="mx-auto w-10 h-10 rounded-full bg-[#F4F4F5] dark:bg-[#18181B] flex items-center justify-center mb-3">
        {icon}
      </div>
      <h3 className="font-display text-sm font-semibold text-[#09090B] dark:text-[#FAFAFA]">{title}</h3>
      {message && <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] mt-1 max-w-md mx-auto">{message}</p>}
      {correlationId && (
        <p className="text-[11px] font-mono text-[#71717A] mt-2">Correlation ID: {correlationId}</p>
      )}
      <div className="mt-4 flex items-center justify-center gap-2">
        {onRetry && (
          <button type="button" onClick={onRetry} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className="w-3.5 h-3.5" />
            <span>Retry</span>
          </button>
        )}
        {actionLabel && onAction && (
          <button type="button" onClick={onAction} className={companyRoleStyles.primaryBtn}>
            <span>{actionLabel}</span>
          </button>
        )}
      </div>
    </div>
  );
};

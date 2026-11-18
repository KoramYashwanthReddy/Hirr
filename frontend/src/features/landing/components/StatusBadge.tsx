import React from 'react';

interface StatusBadgeProps {
  tone?: 'success' | 'danger' | 'accent' | 'neutral';
  withDot?: boolean;
  children: React.ReactNode;
}

export const StatusBadge: React.FC<StatusBadgeProps> = ({
  tone = 'success',
  withDot = false,
  children,
}) => {
  const toneClasses = {
    success:
      'border-status-success-border bg-status-success-bg text-status-success-fg',
    danger:
      'border-status-error-border bg-status-error-bg text-status-error-fg',
    accent: 'border-tier-pro-border bg-tier-pro-bg text-tier-pro',
    neutral: 'border-border-default bg-subtle text-ink-secondary',
  }[tone];

  const dotClasses = {
    success: 'bg-status-success-fg',
    danger: 'bg-status-error-fg',
    accent: 'bg-tier-pro',
    neutral: 'bg-ink-muted',
  }[tone];

  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-[0.6875rem] font-bold tracking-[0.03em] ${toneClasses}`}
    >
      {withDot && (
        <span
          aria-hidden="true"
          className={`inline-block h-1.5 w-1.5 rounded-full ${dotClasses}`}
        />
      )}
      {children}
    </span>
  );
};

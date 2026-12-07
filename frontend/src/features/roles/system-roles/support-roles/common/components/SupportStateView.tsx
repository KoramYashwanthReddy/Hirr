import React from 'react';

interface SupportStateViewProps {
  isLoading?: boolean;
  error?: string | null;
  correlationId?: string | null;
  isEmpty?: boolean;
  emptyMessage?: string;
  onRetry?: () => void;
}

export const SupportStateView: React.FC<SupportStateViewProps> = ({
  isLoading,
  error,
  correlationId,
  isEmpty,
  emptyMessage = 'No records available.',
  onRetry,
}) => {
  if (isLoading) {
    return (
      <div className="ticket-empty" aria-busy="true" role="status">
        Loading workspace data...
      </div>
    );
  }

  if (error) {
    return (
      <div
        role="alert"
        className="ticket-card"
        style={{ borderColor: 'rgba(239, 68, 68, 0.4)', background: 'rgba(239, 68, 68, 0.08)' }}
      >
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
          <div>
            <div style={{ color: '#f87171', fontWeight: 600, fontSize: 13 }}>{error}</div>
            {correlationId && (
              <div style={{ color: '#94a3b8', fontSize: 11, marginTop: 4, fontFamily: 'monospace' }}>
                Correlation ID: {correlationId}
              </div>
            )}
          </div>
          {onRetry && (
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onRetry}>
              Retry
            </button>
          )}
        </div>
      </div>
    );
  }

  if (isEmpty) {
    return <div className="ticket-empty">{emptyMessage}</div>;
  }

  return null;
};

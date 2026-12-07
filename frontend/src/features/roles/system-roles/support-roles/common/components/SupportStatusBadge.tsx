import React from 'react';

interface SupportStatusBadgeProps {
  value: string;
  variant?: 'status' | 'priority' | 'tier';
}

const COLOR_MAP: Record<string, { bg: string; fg: string; border: string }> = {
  OPEN: { bg: 'rgba(234, 179, 8, 0.15)', fg: '#eab308', border: 'rgba(234, 179, 8, 0.3)' },
  NEW: { bg: 'rgba(56, 189, 248, 0.15)', fg: '#38bdf8', border: 'rgba(56, 189, 248, 0.3)' },
  IN_PROGRESS: { bg: 'rgba(59, 130, 246, 0.15)', fg: '#60a5fa', border: 'rgba(59, 130, 246, 0.3)' },
  AWAITING_CUSTOMER: { bg: 'rgba(168, 85, 247, 0.15)', fg: '#c084fc', border: 'rgba(168, 85, 247, 0.3)' },
  RESOLVED: { bg: 'rgba(16, 185, 129, 0.15)', fg: '#34d399', border: 'rgba(16, 185, 129, 0.3)' },
  CLOSED: { bg: 'rgba(148, 163, 184, 0.15)', fg: '#94a3b8', border: 'rgba(148, 163, 184, 0.3)' },
  ESCALATED: { bg: 'rgba(239, 68, 68, 0.18)', fg: '#f87171', border: 'rgba(239, 68, 68, 0.35)' },
  CRITICAL: { bg: 'rgba(239, 68, 68, 0.2)', fg: '#ef4444', border: 'rgba(239, 68, 68, 0.4)' },
  URGENT: { bg: 'rgba(239, 68, 68, 0.2)', fg: '#ef4444', border: 'rgba(239, 68, 68, 0.4)' },
  HIGH: { bg: 'rgba(249, 115, 22, 0.18)', fg: '#fb923c', border: 'rgba(249, 115, 22, 0.35)' },
  MEDIUM: { bg: 'rgba(234, 179, 8, 0.15)', fg: '#fbbf24', border: 'rgba(234, 179, 8, 0.3)' },
  NORMAL: { bg: 'rgba(148, 163, 184, 0.15)', fg: '#94a3b8', border: 'rgba(148, 163, 184, 0.3)' },
  LOW: { bg: 'rgba(148, 163, 184, 0.15)', fg: '#94a3b8', border: 'rgba(148, 163, 184, 0.3)' },
  ACTIVE: { bg: 'rgba(16, 185, 129, 0.15)', fg: '#34d399', border: 'rgba(16, 185, 129, 0.3)' },
  VERIFIED: { bg: 'rgba(16, 185, 129, 0.15)', fg: '#34d399', border: 'rgba(16, 185, 129, 0.3)' },
  BREACHED: { bg: 'rgba(239, 68, 68, 0.2)', fg: '#f87171', border: 'rgba(239, 68, 68, 0.4)' },
};

export const SupportStatusBadge: React.FC<SupportStatusBadgeProps> = ({ value }) => {
  const key = (value || 'UNKNOWN').toUpperCase().replace(/\s+/g, '_');
  const style = COLOR_MAP[key] || COLOR_MAP.NORMAL;

  return (
    <span
      className="status-badge"
      style={{
        background: style.bg,
        color: style.fg,
        border: `1px solid ${style.border}`,
      }}
    >
      {key.replace(/_/g, ' ')}
    </span>
  );
};

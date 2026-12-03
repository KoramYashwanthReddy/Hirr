import React from 'react';
import type { RiskDashboardData } from '../../../types/access-risk.types';

interface Props {
  dashboard: RiskDashboardData | null;
}

export const AccessRiskDashboardCards: React.FC<Props> = ({ dashboard }) => {
  if (!dashboard) {
    return null;
  }

  const cards = [
    { label: 'Active Policies', value: dashboard.activePoliciesCount, tone: 'text-slate-900 dark:text-white' },
    { label: 'Critical / High Open', value: dashboard.criticalOrHighOpenCount, tone: 'text-rose-600 dark:text-rose-400' },
    { label: 'Suspected', value: dashboard.suspectedCount, tone: 'text-amber-600 dark:text-amber-400' },
    { label: 'Verified', value: dashboard.verifiedCount, tone: 'text-blue-600 dark:text-blue-400' },
    { label: 'Remediation Approved', value: dashboard.remediationApprovedCount, tone: 'text-indigo-600 dark:text-indigo-400' },
    { label: 'Remediation Blocked', value: dashboard.remediationBlockedCount, tone: 'text-orange-600 dark:text-orange-400' },
    { label: 'Remediated', value: dashboard.remediatedCount, tone: 'text-emerald-600 dark:text-emerald-400' },
    { label: 'Insufficient Telemetry', value: dashboard.insufficientTelemetryCount, tone: 'text-purple-600 dark:text-purple-400' },
  ];

  return (
    <div className="space-y-3">
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:grid-cols-8">
        {cards.map((card) => (
          <div
            key={card.label}
            className="rounded-xl border border-slate-200 bg-white p-3 shadow-xs dark:border-slate-800 dark:bg-slate-900"
          >
            <p className="text-[11px] font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
              {card.label}
            </p>
            <p className={`mt-1 text-xl font-semibold ${card.tone}`}>{card.value}</p>
          </div>
        ))}
      </div>

      {dashboard.delegationBlockers.length > 0 && (
        <div className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-2 text-xs text-amber-900 dark:border-amber-900/50 dark:bg-amber-950/40 dark:text-amber-200">
          <span className="font-semibold">Fail-Closed Posture:</span> Auto-remediation disabled; Delegation{' '}
          {dashboard.delegationEnabled ? 'enabled' : 'disabled'} ({dashboard.delegationBlockers.join(', ')}).
        </div>
      )}
    </div>
  );
};

import React from 'react';
import type { RemediationDashboardData } from '../../../types/remediation-governance.types';

interface Props {
  dashboard: RemediationDashboardData | null;
}

export const RemediationDashboardCards: React.FC<Props> = ({ dashboard }) => {
  if (!dashboard) return null;

  const cards = [
    { label: 'Open Cases', value: dashboard.openCasesCount, tone: 'text-amber-600 dark:text-amber-400' },
    { label: 'Plan Approved', value: dashboard.planApprovedCasesCount, tone: 'text-blue-600 dark:text-blue-400' },
    { label: 'Executed Remediation', value: dashboard.executedCasesCount, tone: 'text-indigo-600 dark:text-indigo-400' },
    { label: 'Verified & Closed', value: dashboard.verifiedClosedCasesCount, tone: 'text-emerald-600 dark:text-emerald-400' },
    { label: 'Escalated Overdue', value: dashboard.escalatedCasesCount, tone: 'text-rose-600 dark:text-rose-400' },
    { label: 'Requested Exceptions', value: dashboard.requestedExceptionsCount, tone: 'text-purple-600 dark:text-purple-400' },
    { label: 'Active Exceptions', value: dashboard.activeExceptionsCount, tone: 'text-orange-600 dark:text-orange-400' },
    { label: 'Accepted Risks', value: dashboard.acceptedRisksCount, tone: 'text-slate-900 dark:text-white' },
  ];

  return (
    <div className="space-y-3">
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:grid-cols-8">
        {cards.map((c) => (
          <div
            key={c.label}
            className="rounded-xl border border-slate-200 bg-white p-3 shadow-xs dark:border-slate-800 dark:bg-slate-900"
          >
            <p className="text-[11px] font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">{c.label}</p>
            <p className={`mt-1 text-xl font-semibold ${c.tone}`}>{c.value}</p>
          </div>
        ))}
      </div>

      <div className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-2 text-xs text-amber-900 dark:border-amber-900/50 dark:bg-amber-950/40 dark:text-amber-200">
        <span className="font-semibold">Fail-Closed Authorization Boundary:</span> Risk acceptance and governance
        exceptions never grant permissions or bypass protected-permission restrictions. Delegation:{' '}
        {dashboard.delegationEnabled ? 'enabled' : 'disabled'}, Redis: {dashboard.redisEnabled ? 'enabled' : 'disabled'}.
      </div>
    </div>
  );
};

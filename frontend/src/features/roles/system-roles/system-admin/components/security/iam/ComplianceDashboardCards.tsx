import React from 'react';
import type { ComplianceDashboardData } from '../../../types/compliance-governance.types';

interface Props {
  dashboard: ComplianceDashboardData | null;
}

export const ComplianceDashboardCards: React.FC<Props> = ({ dashboard }) => {
  if (!dashboard) return null;

  const cards = [
    { label: 'Configured Controls', value: dashboard.configuredControlsCount, tone: 'text-slate-900 dark:text-white' },
    { label: 'Implemented Controls', value: dashboard.implementedControlsCount, tone: 'text-blue-600 dark:text-blue-400' },
    { label: 'Verified Controls', value: dashboard.verifiedControlsCount, tone: 'text-emerald-600 dark:text-emerald-400' },
    { label: 'Unverified Controls', value: dashboard.unverifiedControlsCount, tone: 'text-amber-600 dark:text-amber-400' },
    { label: 'Effective Controls', value: dashboard.effectiveControlsCount, tone: 'text-teal-600 dark:text-teal-400' },
    { label: 'Compliance Gaps', value: dashboard.gapControlsCount, tone: 'text-rose-600 dark:text-rose-400' },
    { label: 'Missing / Stale Evidence', value: dashboard.missingOrOutdatedEvidenceCount, tone: 'text-orange-600 dark:text-orange-400' },
    { label: 'Validated / Legal Hold', value: `${dashboard.validatedEvidenceCount} / ${dashboard.legalHoldEvidenceCount}`, tone: 'text-indigo-600 dark:text-indigo-400' },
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
        <span className="font-semibold">Audit Honesty & Fail-Closed Posture:</span> Configured/implemented controls are
        distinct from independently verified compliance; no automated regulatory certification is claimed. Delegation:{' '}
        {dashboard.delegationEnabled ? 'enabled' : 'disabled'}, Redis: {dashboard.redisEnabled ? 'enabled' : 'disabled'}.
        {dashboard.unresolvedRecoveryBlockers.length > 0 && (
          <> Unresolved IAM-R1..R6 blockers: {dashboard.unresolvedRecoveryBlockers.join(', ')}.</>
        )}
      </div>
    </div>
  );
};

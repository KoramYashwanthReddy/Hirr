import React from 'react';
import { ClipboardCheck, ShieldAlert } from 'lucide-react';
import type { CertDashboard } from '../../../types/certification.types';

interface Props {
  dashboard: CertDashboard | null;
}

export const CertificationDashboardCards: React.FC<Props> = ({ dashboard }) => {
  if (!dashboard) return null;

  const cards = [
    { label: 'Active Campaigns', value: dashboard.activeCampaignsCount, tone: 'text-emerald-800 bg-emerald-50 border-emerald-200' },
    { label: 'Overdue Campaigns', value: dashboard.overdueCampaignsCount, tone: 'text-rose-800 bg-rose-50 border-rose-200' },
    { label: 'Unreviewed Items', value: dashboard.unreviewedItemsCount, tone: 'text-indigo-800 bg-indigo-50 border-indigo-200' },
    { label: 'Pending Remediation', value: dashboard.pendingRemediationCount, tone: 'text-amber-800 bg-amber-50 border-amber-200' },
    { label: 'Drift Detected', value: dashboard.driftDetectedCount, tone: 'text-red-800 bg-red-50 border-red-200' },
    { label: 'Completed', value: dashboard.completedCampaignsCount, tone: 'text-teal-800 bg-teal-50 border-teal-200' },
  ];

  return (
    <div className="space-y-3">
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
        {cards.map((c) => (
          <div key={c.label} className={`rounded-2xl border p-3.5 shadow-xs ${c.tone}`}>
            <p className="text-[11px] font-semibold uppercase tracking-wide opacity-80">{c.label}</p>
            <p className="mt-1 text-2xl font-bold font-space-grotesk">{c.value}</p>
          </div>
        ))}
      </div>
      <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-200 bg-slate-50 px-4 py-2.5 text-xs text-slate-700">
        <span className="inline-flex items-center gap-1.5 font-medium">
          <ClipboardCheck className="h-3.5 w-3.5 text-blue-600" />
          Certification invariant: Review decisions, remediation execution, and verified access states are tracked separately. Unreviewed access is never auto-retained.
        </span>
        <span className="inline-flex items-center gap-1.5 font-semibold text-amber-800">
          <ShieldAlert className="h-3.5 w-3.5" />
          Delegation: {dashboard.delegationEnabled ? 'ENABLED' : 'DISABLED (Policy V1.0.0)'}
        </span>
      </div>
    </div>
  );
};

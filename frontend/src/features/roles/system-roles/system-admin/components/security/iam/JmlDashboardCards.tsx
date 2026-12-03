import React from 'react';
import { ShieldAlert, Users } from 'lucide-react';
import type { JmlDashboard } from '../../../types/jml-lifecycle.types';

interface Props {
  dashboard: JmlDashboard | null;
}

export const JmlDashboardCards: React.FC<Props> = ({ dashboard }) => {
  if (!dashboard) return null;

  const cards = [
    { label: 'Pending Approval', value: dashboard.pendingApprovalCount, tone: 'text-indigo-800 bg-indigo-50 border-indigo-200' },
    { label: 'Scheduled', value: dashboard.scheduledCount, tone: 'text-sky-800 bg-sky-50 border-sky-200' },
    { label: 'Provisioning Blocked', value: dashboard.provisioningBlockedCount, tone: 'text-red-800 bg-red-50 border-red-200' },
    { label: 'Partial / Failed', value: dashboard.partialOrFailedCount, tone: 'text-rose-800 bg-rose-50 border-rose-200' },
    { label: 'Completed', value: dashboard.completedCount, tone: 'text-emerald-800 bg-emerald-50 border-emerald-200' },
    { label: 'Verified', value: dashboard.verifiedCount, tone: 'text-teal-800 bg-teal-50 border-teal-200' },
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
          <Users className="h-3.5 w-3.5 text-blue-600" />
          JML Breakdown: Joiner ({dashboard.joinerCount}) · Mover ({dashboard.moverCount}) · Leaver ({dashboard.leaverCount}) — Requested, Approved, Provisioned, Revoked &amp; Verified states are tracked separately.
        </span>
        <span className="inline-flex items-center gap-1.5 font-semibold text-amber-800">
          <ShieldAlert className="h-3.5 w-3.5" />
          Delegation: {dashboard.delegationEnabled ? 'ENABLED' : 'DISABLED (Policy V1.0.0)'}
        </span>
      </div>
    </div>
  );
};

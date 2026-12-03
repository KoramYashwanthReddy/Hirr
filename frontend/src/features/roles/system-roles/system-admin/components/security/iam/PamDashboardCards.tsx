import React from 'react';
import { ShieldAlert, ShieldCheck } from 'lucide-react';
import type { PamDashboard } from '../../../types/privileged-access.types';

interface Props {
  dashboard: PamDashboard | null;
}

export const PamDashboardCards: React.FC<Props> = ({ dashboard }) => {
  if (!dashboard) return null;

  const cards = [
    { label: 'Active Eligibilities', value: dashboard.activeEligibilitiesCount, tone: 'text-slate-800 bg-slate-50 border-slate-200' },
    { label: 'Pending Quorum', value: dashboard.pendingApprovalCount, tone: 'text-indigo-800 bg-indigo-50 border-indigo-200' },
    { label: 'Awaiting Step-Up', value: dashboard.awaitingStepUpCount, tone: 'text-amber-800 bg-amber-50 border-amber-200' },
    { label: 'Active Sessions', value: dashboard.activeSessionsCount, tone: 'text-emerald-800 bg-emerald-50 border-emerald-200' },
    { label: 'Activation Blocked', value: dashboard.activationBlockedCount, tone: 'text-red-800 bg-red-50 border-red-200' },
    { label: 'Break-Glass Active', value: dashboard.breakGlassActiveCount, tone: 'text-rose-800 bg-rose-50 border-rose-200' },
    { label: 'Pending Reviews', value: dashboard.pendingEmergencyReviewsCount, tone: 'text-orange-800 bg-orange-50 border-orange-200' },
  ];

  return (
    <div className="space-y-3">
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:grid-cols-7">
        {cards.map((c) => (
          <div key={c.label} className={`rounded-2xl border p-3.5 shadow-xs ${c.tone}`}>
            <p className="text-[11px] font-semibold uppercase tracking-wide opacity-80">{c.label}</p>
            <p className="mt-1 text-2xl font-bold font-space-grotesk">{c.value}</p>
          </div>
        ))}
      </div>
      <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-200 bg-slate-50 px-4 py-2.5 text-xs text-slate-700">
        <span className="inline-flex items-center gap-1.5 font-medium">
          <ShieldCheck className="h-3.5 w-3.5 text-blue-600" />
          Fail-closed PAM: Eligibility grants zero active permissions. Quorum, canonical separation, bound step-up, and verified authority are required.
        </span>
        <span className="inline-flex items-center gap-1.5 font-semibold text-amber-800">
          <ShieldAlert className="h-3.5 w-3.5" />
          Delegation: {dashboard.delegationEnabled ? 'ENABLED' : 'DISABLED (Policy V1.0.0)'}
        </span>
      </div>
    </div>
  );
};

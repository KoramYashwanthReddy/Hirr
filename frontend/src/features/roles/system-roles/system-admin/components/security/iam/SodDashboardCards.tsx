import React from 'react';
import { ShieldAlert, ShieldCheck } from 'lucide-react';
import type { Phase09Readiness, SodDashboard } from '../../../types/sod-governance.types';

interface Props {
  dashboard: SodDashboard | null;
  phase09: Phase09Readiness | null;
}

export const SodDashboardCards: React.FC<Props> = ({ dashboard, phase09 }) => {
  if (!dashboard) return null;

  const cards = [
    { label: 'Active SoD Rules', value: dashboard.activeRulesCount, tone: 'text-slate-800 bg-slate-50 border-slate-200' },
    { label: 'Open Conflicts', value: dashboard.openConflictsCount, tone: 'text-rose-800 bg-rose-50 border-rose-200' },
    { label: 'Under Investigation', value: dashboard.underInvestigationCount, tone: 'text-amber-800 bg-amber-50 border-amber-200' },
    { label: 'Pending Quorum', value: dashboard.pendingApprovalCount, tone: 'text-indigo-800 bg-indigo-50 border-indigo-200' },
    { label: 'Approved (Not Executed)', value: dashboard.approvedReadyCount, tone: 'text-sky-800 bg-sky-50 border-sky-200' },
    { label: 'Execution Blocked', value: dashboard.executionBlockedCount, tone: 'text-red-800 bg-red-50 border-red-200' },
    { label: 'Executed Actions', value: dashboard.executedCount, tone: 'text-emerald-800 bg-emerald-50 border-emerald-200' },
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
          Dual-control invariant: Approval progress and execution status are separate. Approval alone never executes an action.
        </span>
        <span className="inline-flex items-center gap-1.5 font-semibold text-amber-800">
          <ShieldAlert className="h-3.5 w-3.5" />
          Delegation: {dashboard.delegationEnabled ? 'ENABLED' : 'DISABLED (Policy V1.0.0)'}
        </span>
      </div>

      {phase09 && (
        <section className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs text-xs space-y-2">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="font-semibold text-slate-900">{phase09.phase} Integrated Readiness Gate</h2>
            <div className="flex gap-2">
              <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 font-semibold text-emerald-800">Implementation: {phase09.implementationReadiness}</span>
              <span className="rounded-full bg-red-100 px-2.5 py-0.5 font-semibold text-red-800">Activation: {phase09.productionActivationReadiness}</span>
            </div>
          </div>
          <div className="grid gap-2 sm:grid-cols-5">
            {phase09.modules.map((m) => (
              <div key={m.module} className="rounded-xl border border-slate-100 bg-slate-50 p-2.5">
                <div className="font-semibold text-slate-900">{m.module}</div>
                <div className="mt-1 text-[11px] text-slate-600">Impl: {m.implementationReadiness} · Act: {m.activationReadiness}</div>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
};

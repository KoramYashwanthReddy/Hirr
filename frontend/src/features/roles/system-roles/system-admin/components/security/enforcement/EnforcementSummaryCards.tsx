import React from 'react';
import { ShieldCheck, ShieldAlert, Layers, Activity, CheckCircle2, AlertTriangle, XCircle } from 'lucide-react';
import type { EnforcementOverview, ReadinessDecision } from '../../../types/enforcement.types';

interface EnforcementSummaryCardsProps {
  overview: EnforcementOverview | null;
  loading: boolean;
}

const readinessBadge = (decision: ReadinessDecision | undefined) => {
  if (decision === 'GO') {
    return (
      <span className="inline-flex items-center gap-1 rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">
        <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
        GO
      </span>
    );
  }
  if (decision === 'CONDITIONAL_GO') {
    return (
      <span className="inline-flex items-center gap-1 rounded-full border border-amber-200 bg-amber-50 px-2.5 py-0.5 text-xs font-semibold text-amber-800">
        <AlertTriangle className="h-3.5 w-3.5" aria-hidden="true" />
        CONDITIONAL_GO
      </span>
    );
  }
  return (
    <span className="inline-flex items-center gap-1 rounded-full border border-rose-200 bg-rose-50 px-2.5 py-0.5 text-xs font-semibold text-rose-800">
      <XCircle className="h-3.5 w-3.5" aria-hidden="true" />
      {decision ?? 'NO_GO'}
    </span>
  );
};

export const EnforcementSummaryCards: React.FC<EnforcementSummaryCardsProps> = ({ overview, loading }) => {
  if (loading && !overview) {
    return (
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4" aria-busy="true">
        {[1, 2, 3, 4].map((idx) => (
          <div key={idx} className="h-28 animate-pulse rounded-2xl border border-slate-200 bg-white p-5" />
        ))}
      </div>
    );
  }

  return (
    <section aria-labelledby="enforcement-overview-heading" className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 id="enforcement-overview-heading" className="text-sm font-bold uppercase tracking-wider text-slate-600">
          Distributed Policy Enforcement Telemetry
        </h2>
        <div className="flex items-center gap-2 text-xs text-slate-600">
          <span>Module 40 Impl:</span>
          {readinessBadge(overview?.module40Readiness)}
          <span className="ml-2">Phase 08 Impl:</span>
          {readinessBadge(overview?.phase08Readiness)}
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
            <span>Domain Adapters</span>
            <Layers className="h-4 w-4 text-blue-600" aria-hidden="true" />
          </div>
          <p className="mt-2 font-mono text-2xl font-bold text-slate-900">
            {overview ? `${overview.compatibleAdapters}/${overview.registeredAdapters}` : '0/0'}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            Compatible / Registered ({overview?.incompatibleAdapters ?? 0} incompatible)
          </p>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
            <span>Enforcement Points</span>
            <ShieldCheck className="h-4 w-4 text-blue-600" aria-hidden="true" />
          </div>
          <p className="mt-2 font-mono text-2xl font-bold text-slate-900">
            {overview ? `${overview.verifiedEnforcementPoints}/${overview.discoveredEnforcementPoints}` : '0/0'}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            Verified / Discovered ({overview?.missingEnforcementPoints ?? 0} missing)
          </p>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
            <span>Policy Consumers</span>
            <Activity className="h-4 w-4 text-blue-600" aria-hidden="true" />
          </div>
          <p className="mt-2 font-mono text-2xl font-bold text-slate-900">
            {overview ? `${overview.acknowledgedConsumers}/${overview.totalConsumers}` : '0/0'}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            Acknowledged ({overview?.staleConsumers ?? 0} stale)
          </p>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
            <span>Parity &amp; Discrepancies</span>
            <ShieldAlert className="h-4 w-4 text-amber-600" aria-hidden="true" />
          </div>
          <p className="mt-2 font-mono text-2xl font-bold text-slate-900">
            {overview ? `${overview.comparabilityPct}%` : '0%'}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {overview?.decisionComparisons ?? 0} comparisons · {overview?.unresolvedSecurityDiscrepancies ?? 0} blockers
          </p>
        </div>
      </div>
    </section>
  );
};

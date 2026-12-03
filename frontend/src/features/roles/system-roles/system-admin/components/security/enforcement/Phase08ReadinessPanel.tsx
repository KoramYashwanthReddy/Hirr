import React from 'react';
import { CheckCircle2, XCircle, AlertTriangle, PlayCircle } from 'lucide-react';
import type { Phase08ReadinessReport, ReadinessDecision } from '../../../types/enforcement.types';

interface Phase08ReadinessPanelProps {
  report: Phase08ReadinessReport | null;
  busyAction: string | null;
  onRunVerification: (scope: string) => void;
}

const badge = (decision: ReadinessDecision) => {
  const cls =
    decision === 'GO'
      ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
      : decision === 'CONDITIONAL_GO'
        ? 'border-amber-200 bg-amber-50 text-amber-800'
        : 'border-rose-200 bg-rose-50 text-rose-800';
  const Icon = decision === 'GO' ? CheckCircle2 : decision === 'CONDITIONAL_GO' ? AlertTriangle : XCircle;
  return (
    <span className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-xs font-bold ${cls}`}>
      <Icon className="h-3.5 w-3.5" aria-hidden="true" />
      {decision}
    </span>
  );
};

export const Phase08ReadinessPanel: React.FC<Phase08ReadinessPanelProps> = ({
  report,
  busyAction,
  onRunVerification,
}) => {
  if (!report) {
    return (
      <section className="rounded-2xl border border-slate-200 bg-white p-6 text-xs text-slate-500">
        Phase 08 readiness telemetry is currently unavailable.
      </section>
    );
  }

  return (
    <section aria-labelledby="phase08-readiness-heading" className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 id="phase08-readiness-heading" className="text-base font-bold font-display text-slate-900">
            Phase 08 Gate &amp; Module 41 Dependency Handoff
          </h2>
          <p className="text-xs text-slate-500">
            Independent evidence-based readiness across Modules 36–40, PostgreSQL, Redis, and Module 41 prerequisites.
          </p>
        </div>
        <button
          type="button"
          disabled={busyAction === 'verify:PHASE_08'}
          onClick={() => onRunVerification('PHASE_08')}
          className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-3.5 py-2 text-xs font-bold text-white hover:bg-blue-700 disabled:opacity-50 cursor-pointer"
        >
          <PlayCircle className="h-3.5 w-3.5" aria-hidden="true" />
          Record Verification Run
        </button>
      </div>

      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 text-xs">
        <div className="rounded-xl border border-slate-200 p-3.5 flex items-center justify-between">
          <span className="font-semibold text-slate-700">Module 40 Implementation</span>
          {badge(report.module40ImplementationReadiness)}
        </div>
        <div className="rounded-xl border border-slate-200 p-3.5 flex items-center justify-between">
          <span className="font-semibold text-slate-700">Module 40 Prod Activation</span>
          {badge(report.module40ProductionActivationReadiness)}
        </div>
        <div className="rounded-xl border border-slate-200 p-3.5 flex items-center justify-between">
          <span className="font-semibold text-slate-700">Phase 08 Security Gate</span>
          {badge(report.phase08SecurityReadiness)}
        </div>
        <div className="rounded-xl border border-slate-200 p-3.5 flex items-center justify-between">
          <span className="font-semibold text-slate-700">Module 41 Dependencies</span>
          {badge(report.module41DependencyReadiness)}
        </div>
        <div className="rounded-xl border border-slate-200 p-3.5 flex items-center justify-between">
          <span className="font-semibold text-slate-700">App-Wide Migration</span>
          {badge(report.applicationWideMigrationReadiness)}
        </div>
        <div className="rounded-xl border border-slate-200 p-3.5 flex items-center justify-between">
          <span className="font-semibold text-slate-700">PostgreSQL / Redis</span>
          <span className="font-mono font-bold text-slate-800">
            PG:{report.postgresConnected ? 'OK' : 'DOWN'} · Redis:{report.redisConnected ? 'OK' : 'OFFLINE'}
          </span>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 md:grid-cols-2 text-xs">
        <div className="rounded-xl border border-slate-200 bg-slate-50 p-4 space-y-2">
          <h3 className="font-bold text-slate-900">Modules 36–40 Verification Status</h3>
          <ul className="space-y-1.5">
            {Object.entries(report.module36To40Status).map(([mod, status]) => (
              <li key={mod} className="flex items-center justify-between gap-2">
                <span className="text-slate-700">{mod}</span>
                <span className="font-mono font-semibold text-slate-900">{status}</span>
              </li>
            ))}
          </ul>
        </div>
        <div className="rounded-xl border border-amber-200 bg-amber-50/70 p-4 space-y-2">
          <h3 className="font-bold text-amber-950">Remaining Activation Blockers</h3>
          <ul className="list-disc pl-4 space-y-1 text-amber-900">
            {report.remainingBlockers.map((b) => (
              <li key={b} className="font-mono text-[11px]">{b}</li>
            ))}
          </ul>
        </div>
      </div>
    </section>
  );
};

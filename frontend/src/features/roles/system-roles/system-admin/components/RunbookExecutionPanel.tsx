import React from 'react';
import { Play, Zap, Trash2, ShieldAlert, CheckCircle2, History } from 'lucide-react';
import { RunbookAction, RunbookExecutionResult } from '../types/system-admin.types';
import { SYSTEM_RUNBOOKS } from '../data/system-admin.data';
import { systemAdminStyles } from '../styles/system-admin.styles';

interface RunbookExecutionPanelProps {
  isExecuting: boolean;
  lastResult: RunbookExecutionResult | null;
  onExecute: (runbookId: string) => void;
}

export const RunbookExecutionPanel: React.FC<RunbookExecutionPanelProps> = ({
  isExecuting,
  lastResult,
  onExecute,
}) => {
  return (
    <div className={systemAdminStyles.card}>
      <div className={systemAdminStyles.cardHeader}>
        <div>
          <h2 className={systemAdminStyles.cardTitle}>
            <Zap className="w-4 h-4 text-amber-500" />
            <span>Automated Operational Runbooks</span>
          </h2>
          <p className={systemAdminStyles.cardSubtitle}>
            Pre-certified operational procedures with distributed idempotency locks
          </p>
        </div>
      </div>

      {lastResult && (
        <div className="mb-6 p-4 rounded-xl bg-slate-900 text-white border border-slate-700/60 shadow-xs flex items-start gap-3">
          <CheckCircle2 className="w-4 h-4 text-emerald-400 mt-0.5 shrink-0" />
          <div className="space-y-1 text-xs">
            <div className="font-semibold text-slate-200">
              Runbook Completed &bull; <span className="text-slate-400 font-mono">{lastResult.correlationId}</span>
            </div>
            <div className="text-slate-300">{lastResult.message}</div>
            <div className="text-[11px] text-slate-400 font-mono">Timestamp: {lastResult.executedAt}</div>
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        {SYSTEM_RUNBOOKS.map((runbook) => {
          const isHighRisk = runbook.riskLevel === 'HIGH';
          return (
            <div
              key={runbook.id}
              className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 hover:bg-white hover:border-slate-300 transition-all flex flex-col justify-between"
            >
              <div>
                <div className="flex items-center justify-between gap-2 mb-2">
                  <span className="text-xs font-mono font-bold text-slate-700 uppercase">
                    {runbook.category}
                  </span>
                  <span
                    className={
                      isHighRisk
                        ? systemAdminStyles.badgeRed
                        : runbook.riskLevel === 'MEDIUM'
                        ? systemAdminStyles.badgeAmber
                        : systemAdminStyles.badgeGreen
                    }
                  >
                    {runbook.riskLevel} RISK
                  </span>
                </div>
                <h3 className="text-sm font-bold text-slate-900 leading-snug">{runbook.name}</h3>
                <p className="text-xs text-slate-500 mt-1 leading-relaxed">{runbook.description}</p>
              </div>

              <div className="mt-4 pt-3 border-t border-slate-100 flex items-center justify-between">
                <span className="text-[11px] text-slate-400">
                  {runbook.isSafeDuringPeak ? 'Peak Safe' : 'Maintenance Only'}
                </span>
                <button
                  type="button"
                  onClick={() => onExecute(runbook.id)}
                  disabled={isExecuting}
                  className={
                    isHighRisk
                      ? 'inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-rose-50 text-rose-700 border border-rose-200 hover:bg-rose-100 transition-colors disabled:opacity-50 cursor-pointer'
                      : systemAdminStyles.buttonPrimary
                  }
                >
                  <Play className="w-3 h-3" />
                  <span>Execute</span>
                </button>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

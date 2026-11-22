import React from 'react';
import { AlertCircle, Clock, CheckCircle2, RotateCw, Play } from 'lucide-react';
import { DunningMetrics } from '../../../types/system-admin-billing.types';

interface Props {
  metrics: DunningMetrics | null;
  onTriggerSweep: () => void;
}

export const DunningMetricsSection: React.FC<Props> = ({ metrics, onTriggerSweep }) => {
  const symbol = metrics?.currency === 'INR' ? '₹' : '$';

  const cards = [
    {
      label: 'ACTIVE DUNNING CASES',
      val: String(metrics?.activeCases ?? 0),
      sub: 'Accounts currently in automated recovery cycle',
      icon: AlertCircle,
      color: 'bg-rose-50 text-rose-700 border-rose-200/60',
    },
    {
      label: 'CASES IN GRACE PERIOD',
      val: String(metrics?.casesInGracePeriod ?? 0),
      sub: 'Full service access retained pending retry',
      icon: Clock,
      color: 'bg-amber-50 text-amber-700 border-amber-200/60',
    },
    {
      label: 'DELINQUENT / PAST DUE',
      val: String(metrics?.casesPastDue ?? 0),
      sub: 'Service restricted, awaiting manual resolution',
      icon: AlertCircle,
      color: 'bg-rose-50 text-rose-700 border-rose-200/60',
    },
    {
      label: 'RECOVERY RATE',
      val: `${metrics?.recoveryRatePercent ?? 0}%`,
      sub: `${symbol}${(metrics?.recoveredRevenue ?? 0).toLocaleString()} recovered this month`,
      icon: CheckCircle2,
      color: 'bg-emerald-50 text-emerald-700 border-emerald-200/60',
    },
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <RotateCw className="w-5 h-5 text-amber-600" />
            <h1 className="text-xl font-bold text-slate-900 tracking-tight font-display">
              Dunning Engine & Automated Payment Recovery
            </h1>
          </div>
          <p className="text-xs text-slate-500 mt-0.5">
            Grace period monitoring, exponential backoff retries, tenant suspension triggers, and loss prevention.
          </p>
        </div>
        <button
          type="button"
          onClick={onTriggerSweep}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 transition-colors shadow-xs cursor-pointer self-start sm:self-auto"
        >
          <Play className="w-3.5 h-3.5" />
          Dispatch Retry Queue Now
        </button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
        {cards.map((c, i) => {
          const Icon = c.icon;
          return (
            <div
              key={i}
              className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs flex items-center justify-between"
            >
              <div>
                <p className="text-[10px] font-mono uppercase tracking-wider font-semibold text-slate-400">
                  {c.label}
                </p>
                <p className="text-2xl font-black text-slate-900 mt-1 font-display">{c.val}</p>
                <p className="text-[11px] text-slate-500 mt-0.5">{c.sub}</p>
              </div>
              <div className={`w-11 h-11 rounded-xl flex items-center justify-center border ${c.color}`}>
                <Icon className="w-5 h-5" />
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

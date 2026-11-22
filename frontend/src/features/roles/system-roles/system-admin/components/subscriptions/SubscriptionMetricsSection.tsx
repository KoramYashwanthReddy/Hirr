import React from 'react';
import { ShieldCheck, AlertTriangle, Clock, Ban, RefreshCw, Layers } from 'lucide-react';
import { SubscriptionLifecycleMetrics } from '../../types/system-admin-billing.types';

interface Props {
  metrics: SubscriptionLifecycleMetrics | null;
  onSweep?: () => void;
  isSweeping?: boolean;
}

export const SubscriptionMetricsSection: React.FC<Props> = ({ metrics, onSweep, isSweeping }) => {
  const cards = [
    {
      label: 'ACTIVE TENANTS',
      val: metrics?.activeSubscriptions ?? 0,
      sub: 'Current contracted active',
      icon: ShieldCheck,
      color: 'emerald',
      bg: 'bg-emerald-50 text-emerald-700 border-emerald-200/60',
    },
    {
      label: 'IN GRACE PERIOD',
      val: metrics?.inGracePeriodSubscriptions ?? 0,
      sub: 'Payment retry window open',
      icon: Clock,
      color: 'amber',
      bg: 'bg-amber-50 text-amber-700 border-amber-200/60',
    },
    {
      label: 'CANCEL SCHEDULED',
      val: metrics?.cancelScheduledSubscriptions ?? 0,
      sub: 'Terminates at period end',
      icon: AlertTriangle,
      color: 'purple',
      bg: 'bg-purple-50 text-purple-700 border-purple-200/60',
    },
    {
      label: 'PAST DUE / EXPIRED',
      val: (metrics?.pastDueSubscriptions ?? 0) + (metrics?.expiredSubscriptions ?? 0),
      sub: 'Requires recovery or renewal',
      icon: Ban,
      color: 'rose',
      bg: 'bg-rose-50 text-rose-700 border-rose-200/60',
    },
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <Layers className="w-5 h-5 text-blue-600" />
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Enterprise Subscriptions</h1>
          </div>
          <p className="text-xs text-slate-500 mt-0.5">
            Real-time multi-tenant subscription lifecycles, dunning states, and automated renewal sweeps.
          </p>
        </div>
        {onSweep && (
          <button
            type="button"
            onClick={onSweep}
            disabled={isSweeping}
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white border border-slate-200 text-slate-700 hover:bg-slate-50 hover:border-slate-300 shadow-xs transition-colors cursor-pointer disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-blue-600 ${isSweeping ? 'animate-spin' : ''}`} />
            Trigger Dunning Sweep
          </button>
        )}
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
        {cards.map((c, i) => {
          const Icon = c.icon;
          return (
            <div key={i} className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs flex items-center justify-between">
              <div>
                <p className="text-[10px] font-mono uppercase tracking-wider font-semibold text-slate-400">{c.label}</p>
                <p className="text-2xl font-bold text-slate-900 mt-1">{c.val}</p>
                <p className="text-[11px] text-slate-500 mt-0.5">{c.sub}</p>
              </div>
              <div className={`w-11 h-11 rounded-xl flex items-center justify-center border ${c.bg}`}>
                <Icon className="w-5 h-5" />
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

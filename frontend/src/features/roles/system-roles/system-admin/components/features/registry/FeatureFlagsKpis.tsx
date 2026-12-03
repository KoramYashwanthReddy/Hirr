import React from 'react';
import { Flag, CheckCircle2, XCircle, Archive } from 'lucide-react';
import { FeatureFlagStats } from '../../../types/system-admin-features.types';

interface Props {
  stats: FeatureFlagStats | null;
  loading: boolean;
}

export const FeatureFlagsKpis: React.FC<Props> = ({ stats, loading }) => {
  const cards = [
    {
      label: 'TOTAL FLAGS',
      value: loading ? '…' : String(stats?.totalFlags ?? 0),
      sub: 'Platform toggles registered',
      icon: Flag,
      iconColor: 'text-blue-600',
      iconBg: 'bg-blue-50',
    },
    {
      label: 'ENABLED ACTIVE',
      value: loading ? '…' : String(stats?.enabledFlags ?? 0),
      sub: 'Production runtime active',
      icon: CheckCircle2,
      iconColor: 'text-emerald-600',
      iconBg: 'bg-emerald-50',
    },
    {
      label: 'DISABLED FLAGS',
      value: loading ? '…' : String(stats?.disabledFlags ?? 0),
      sub: 'Dark-launched or offline',
      icon: XCircle,
      iconColor: 'text-amber-600',
      iconBg: 'bg-amber-50',
    },
    {
      label: 'ARCHIVED RETIRED',
      value: loading ? '…' : String(stats?.archivedFlags ?? 0),
      sub: 'Decommissioned toggles',
      icon: Archive,
      iconColor: 'text-slate-600',
      iconBg: 'bg-slate-100',
    },
  ];

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      {cards.map((c) => {
        const Icon = c.icon;
        return (
          <div key={c.label} className="p-5 rounded-2xl border border-slate-200/90 bg-white shadow-xs flex flex-col gap-3">
            <div className="flex items-center justify-between">
              <span className="text-[10px] font-bold text-slate-500 uppercase tracking-wider">{c.label}</span>
              <div className={`p-2 rounded-lg ${c.iconBg} ${c.iconColor}`}>
                <Icon className="w-4 h-4" />
              </div>
            </div>
            <div>
              <div className="text-3xl font-bold font-space-grotesk tracking-tight text-slate-900">{c.value}</div>
              <div className="mt-1 text-xs text-slate-500">{c.sub}</div>
            </div>
          </div>
        );
      })}
    </div>
  );
};

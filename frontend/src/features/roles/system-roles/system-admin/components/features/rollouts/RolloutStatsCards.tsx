import React from 'react';
import { Sliders, Play, Pause, Square, FileEdit } from 'lucide-react';
import type { RolloutStats } from '../../../types/system-admin-features.types';

export const RolloutStatsCards: React.FC<{ stats: RolloutStats | null; loading: boolean }> = ({ stats, loading }) => {
  const cards = [
    { label: 'TOTAL ROLLOUTS', value: loading ? '…' : String(stats?.totalRollouts ?? 0), sub: 'All canary workflows', icon: Sliders, color: 'text-blue-600', bg: 'bg-blue-50' },
    { label: 'ACTIVE DEPLOYED', value: loading ? '…' : String(stats?.activeRollouts ?? 0), sub: 'Live percentage traffic', icon: Play, color: 'text-emerald-600', bg: 'bg-emerald-50' },
    { label: 'PAUSED STAGED', value: loading ? '…' : String(stats?.pausedRollouts ?? 0), sub: 'Halted for investigation', icon: Pause, color: 'text-amber-600', bg: 'bg-amber-50' },
    { label: 'STOPPED ROLLED BACK', value: loading ? '…' : String(stats?.stoppedRollouts ?? 0), sub: 'Traffic cut to 0%', icon: Square, color: 'text-rose-600', bg: 'bg-rose-50' },
    { label: 'DRAFT STAGED', value: loading ? '…' : String(stats?.draftRollouts ?? 0), sub: 'Ready for activation', icon: FileEdit, color: 'text-slate-600', bg: 'bg-slate-100' },
  ];

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
      {cards.map((c) => {
        const Icon = c.icon;
        return (
          <div key={c.label} className="p-5 rounded-2xl border border-slate-200/90 bg-white shadow-xs flex flex-col gap-3">
            <div className="flex items-center justify-between">
              <span className="text-[10px] font-bold text-slate-500 uppercase tracking-wider">{c.label}</span>
              <div className={`p-2 rounded-lg ${c.bg} ${c.color}`}><Icon className="w-4 h-4" /></div>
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

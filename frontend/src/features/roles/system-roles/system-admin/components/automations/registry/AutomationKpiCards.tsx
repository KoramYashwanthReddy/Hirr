import React from 'react';
import { Bot, Play, Pause, AlertTriangle, ShieldCheck, ShieldAlert } from 'lucide-react';
import {
  AutomationStats,
  EmergencyControlStatus,
} from '../../../types/system-admin-automations.types';

interface Props {
  stats: AutomationStats | null;
  emergencyStatus: EmergencyControlStatus | null;
  loading: boolean;
}

export const AutomationKpiCards: React.FC<Props> = ({ stats, emergencyStatus, loading }) => {
  const isKillSwitchActive = emergencyStatus?.globalKillSwitchActive ?? false;

  const cards = [
    {
      label: 'TOTAL AUTOMATION RULES',
      value: loading ? '…' : String(stats?.totalRules ?? 0),
      sub: 'Declarative platform workflows',
      icon: Bot,
      color: 'text-blue-600',
      bg: 'bg-blue-50',
    },
    {
      label: 'ACTIVE ENGINE RULES',
      value: loading ? '…' : String(stats?.activeRules ?? 0),
      sub: 'Evaluating runtime domain triggers',
      icon: Play,
      color: 'text-emerald-600',
      bg: 'bg-emerald-50',
    },
    {
      label: 'PAUSED WORKFLOWS',
      value: loading ? '…' : String(stats?.pausedRules ?? 0),
      sub: 'Temporarily suspended workflows',
      icon: Pause,
      color: 'text-amber-600',
      bg: 'bg-amber-50',
    },
    {
      label: 'EXECUTION FAILURES',
      value: loading ? '…' : String(stats?.failedExecutions ?? 0),
      sub: 'Failed or dead-lettered events',
      icon: AlertTriangle,
      color: 'text-rose-600',
      bg: 'bg-rose-50',
    },
  ];

  return (
    <div className="space-y-4">
      {/* Global Emergency Status Banner */}
      <div className={`p-4 rounded-2xl border flex flex-col sm:flex-row sm:items-center justify-between gap-3 ${
        isKillSwitchActive
          ? 'bg-rose-50/80 border-rose-300 text-rose-900'
          : 'bg-emerald-50/70 border-emerald-200 text-emerald-900'
      }`}>
        <div className="flex items-center gap-3">
          <div className={`p-2 rounded-xl ${isKillSwitchActive ? 'bg-rose-100 text-rose-700' : 'bg-emerald-100 text-emerald-700'}`}>
            {isKillSwitchActive ? <ShieldAlert className="w-5 h-5" /> : <ShieldCheck className="w-5 h-5" />}
          </div>
          <div>
            <div className="font-bold text-sm flex items-center gap-2">
              <span>Global Automation Engine:</span>
              <span className={`px-2 py-0.5 rounded-full text-[10px] font-extrabold uppercase tracking-wider ${
                isKillSwitchActive ? 'bg-rose-600 text-white' : 'bg-emerald-600 text-white'
              }`}>
                {isKillSwitchActive ? 'KILL SWITCH ENGAGED' : 'OPERATIONAL'}
              </span>
            </div>
            <p className="text-xs text-slate-600 mt-0.5">
              {isKillSwitchActive
                ? `Emergency Stop Active: ${emergencyStatus?.globalKillSwitchReason || 'Manual safety halt'}`
                : 'All background event workers, outbox processors, and declarative handlers running normally.'}
            </p>
          </div>
        </div>
      </div>

      {/* KPI Cards Grid */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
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
    </div>
  );
};

import React from 'react';
import {
  Ticket,
  Flame,
  CheckCircle2,
  Clock,
  HeartHandshake,
  UserCheck,
} from 'lucide-react';
import { SupportKpis } from '../../types/system-admin-support.types';

export interface SupportKpiCardsProps {
  metrics: SupportKpis | null;
}

export const SupportKpiCards: React.FC<SupportKpiCardsProps> = ({ metrics }) => {
  if (!metrics) return null;

  const cards = [
    {
      title: 'Active Open Tickets',
      value: metrics.totalOpenTickets,
      detail: `${metrics.unassignedQueueCount} in unassigned triage`,
      icon: Ticket,
      color: 'blue',
    },
    {
      title: 'P1 Major Incidents',
      value: metrics.p1CriticalIncidents,
      detail: metrics.p1CriticalIncidents > 0 ? 'Active war room bridge open' : 'Normal operating status',
      icon: Flame,
      color: metrics.p1CriticalIncidents > 0 ? 'rose' : 'emerald',
      pulse: metrics.p1CriticalIncidents > 0,
    },
    {
      title: 'SLA Compliance Rate',
      value: `${metrics.slaCompliancePercentage}%`,
      detail: 'Target > 99.0% (Diamond / Platinum)',
      icon: CheckCircle2,
      color: 'emerald',
    },
    {
      title: 'Mean Time to Resolve',
      value: `${metrics.mttrMinutes} min`,
      detail: `FCR rate: ${metrics.firstContactResolutionRate}%`,
      icon: Clock,
      color: 'indigo',
    },
    {
      title: 'CSAT Satisfaction',
      value: `${metrics.csatAverage} / 5.0`,
      detail: 'Based on 480 verified enterprise surveys',
      icon: HeartHandshake,
      color: 'amber',
    },
    {
      title: 'Agent Workforce',
      value: `${metrics.activeAgentsOnline} / ${metrics.totalAgentsCapacity}`,
      detail: 'Tier 1 to Tier 3 on-call staffing',
      icon: UserCheck,
      color: 'cyan',
    },
  ];

  return (
    <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3.5 mb-6">
      {cards.map((c, idx) => {
        const Icon = c.icon;
        return (
          <div
            key={idx}
            className="p-3.5 bg-white rounded-2xl border border-slate-200 shadow-xs hover:border-slate-300 transition-all flex flex-col justify-between"
          >
            <div className="flex items-center justify-between mb-2">
              <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider truncate">
                {c.title}
              </span>
              <div
                className={`w-7 h-7 rounded-lg flex items-center justify-center shrink-0 ${
                  c.color === 'rose'
                    ? 'bg-rose-50 text-rose-600'
                    : c.color === 'emerald'
                    ? 'bg-emerald-50 text-emerald-600'
                    : c.color === 'indigo'
                    ? 'bg-indigo-50 text-indigo-600'
                    : c.color === 'amber'
                    ? 'bg-amber-50 text-amber-600'
                    : c.color === 'cyan'
                    ? 'bg-cyan-50 text-cyan-600'
                    : 'bg-blue-50 text-blue-600'
                }`}
              >
                <Icon className={`w-4 h-4 ${c.pulse ? 'animate-pulse' : ''}`} />
              </div>
            </div>
            <div>
              <div className="text-xl font-bold font-display text-slate-900 tracking-tight">
                {c.value}
              </div>
              <div className="text-[10px] text-slate-400 mt-0.5 truncate font-medium">
                {c.detail}
              </div>
            </div>
          </div>
        );
      })}
    </div>
  );
};

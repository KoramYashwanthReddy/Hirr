import React from 'react';
import { Briefcase, CheckCircle2, FileClock, Users } from 'lucide-react';
import type { CompanyJobStatsDto } from '../../types/company-jobs.types';

interface Props {
  stats: CompanyJobStatsDto | null;
}

export const CompanyJobsKpiStrip: React.FC<Props> = ({ stats }) => {
  if (!stats) return null;

  const cards = [
    {
      label: 'TOTAL REQUISITIONS',
      value: stats.totalJobs ?? 0,
      sub: stats.quotaLimit != null
        ? `Quota ${stats.quotaUsed ?? 0} / ${stats.quotaLimit}${stats.planName ? ` · ${stats.planName}` : ''}`
        : (stats.planName || 'All company postings'),
      icon: Briefcase,
      tone: 'text-slate-900',
      iconBg: 'bg-blue-50 text-blue-600',
    },
    {
      label: 'ACTIVE POSTINGS',
      value: stats.activeJobs ?? 0,
      sub: `${stats.pausedJobs ?? 0} paused · ${stats.closedJobs ?? 0} closed`,
      icon: CheckCircle2,
      tone: 'text-emerald-700',
      iconBg: 'bg-emerald-50 text-emerald-600',
    },
    {
      label: 'DRAFT & APPROVAL QUEUE',
      value: (stats.draftJobs ?? 0) + (stats.pendingApprovalJobs ?? 0),
      sub: `${stats.expiringSoonJobs ?? 0} expiring soon`,
      icon: FileClock,
      tone: 'text-amber-700',
      iconBg: 'bg-amber-50 text-amber-600',
    },
    {
      label: 'TALENT FUNNEL',
      value: stats.totalApplicants ?? 0,
      sub: `${stats.activePipeline ?? 0} in pipeline · ${stats.totalHires ?? 0} hired`,
      icon: Users,
      tone: 'text-blue-700',
      iconBg: 'bg-indigo-50 text-indigo-600',
    },
  ];

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      {cards.map((c) => {
        const Icon = c.icon;
        return (
          <div key={c.label} className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs flex flex-col gap-2.5">
            <div className="flex items-center justify-between">
              <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-500">{c.label}</span>
              <div className={`p-2 rounded-xl ${c.iconBg}`}><Icon className="w-4 h-4" /></div>
            </div>
            <div>
              <div className={`font-space-grotesk text-2xl font-bold tracking-tight ${c.tone}`}>{c.value}</div>
              <div className="mt-1 text-xs text-slate-500 truncate">{c.sub}</div>
            </div>
          </div>
        );
      })}
    </div>
  );
};

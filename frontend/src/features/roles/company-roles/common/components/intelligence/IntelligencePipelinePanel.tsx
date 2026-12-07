import React from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import {
  FunnelStageItem,
  RecruitmentOverviewMetrics,
  TrendPointItem,
} from '../../types/company-intelligence.types';
import { CompanyStateBanner } from '../index';

export interface IntelligencePipelinePanelProps {
  overview: RecruitmentOverviewMetrics;
  stages: FunnelStageItem[];
  trend: TrendPointItem[];
}

export const IntelligencePipelinePanel: React.FC<IntelligencePipelinePanelProps> = ({
  overview,
  stages,
  trend,
}) => {
  const maxTrend = Math.max(1, ...trend.map((t) => Number(t.count || 0)));

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        <div className={companyRoleStyles.card}>
          <div className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Application → Interview</div>
          <div className="mt-1 font-display text-2xl font-bold text-[#2563EB]">{Number(overview.applicationToInterviewRate ?? 0).toFixed(1)}%</div>
          <div className="mt-1 text-xs text-[#71717A]">Avg {Number(overview.averageTimeToInterviewDays ?? 0).toFixed(1)} days to interview</div>
        </div>
        <div className={companyRoleStyles.card}>
          <div className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Interview → Offer</div>
          <div className="mt-1 font-display text-2xl font-bold text-emerald-600 dark:text-emerald-400">{Number(overview.interviewToOfferRate ?? 0).toFixed(1)}%</div>
          <div className="mt-1 text-xs text-[#71717A]">Offer acceptance: {Number(overview.offerAcceptanceRate ?? 0).toFixed(1)}%</div>
        </div>
        <div className={companyRoleStyles.card}>
          <div className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Overall Hire Conversion</div>
          <div className="mt-1 font-display text-2xl font-bold">{Number(overview.overallConversionRate ?? 0).toFixed(1)}%</div>
          <div className="mt-1 text-xs text-[#71717A]">Avg {Number(overview.averageTimeToHireDays ?? 0).toFixed(1)} days to hire</div>
        </div>
      </div>

      <section aria-labelledby="pipeline-stages-title" className={companyRoleStyles.card}>
        <div className={companyRoleStyles.cardHeader}>
          <h3 id="pipeline-stages-title" className={companyRoleStyles.sectionTitle}>Hiring Pipeline Stages</h3>
          <span className="text-xs text-[#71717A]">{overview.totalApplications} total applications</span>
        </div>
        {stages.length === 0 ? (
          <CompanyStateBanner variant="empty" title="No pipeline stages yet" message="Stage distribution will appear once candidates apply." />
        ) : (
          <div className="space-y-3">
            {stages.map((s) => {
              const pct = Math.min(100, Math.max(0, Number(s.percentage ?? 0)));
              return (
                <div key={s.status} className="space-y-1">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-medium">{s.status.replace(/_/g, ' ')}</span>
                    <span className="text-[#71717A]">{s.count} ({pct.toFixed(1)}%)</span>
                  </div>
                  <div className="h-2 rounded-full bg-[#F4F4F5] dark:bg-[#27272A] overflow-hidden">
                    <div className="h-full rounded-full bg-[#2563EB] transition-all" style={{ width: `${pct}%` }} />
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>

      {trend.length > 0 && (
        <section aria-labelledby="trend-title" className={companyRoleStyles.card}>
          <div className={companyRoleStyles.cardHeader}>
            <h3 id="trend-title" className={companyRoleStyles.sectionTitle}>Daily Applications Trend</h3>
            <span className="text-xs text-[#71717A]">Last {trend.length} data points</span>
          </div>
          <div className="flex items-end gap-1.5 h-32 pt-2">
            {trend.slice(-21).map((pt) => {
              const h = Math.max(6, Math.round((Number(pt.count || 0) / maxTrend) * 100));
              return (
                <div key={pt.period} className="flex-1 flex flex-col items-center gap-1 min-w-0" title={`${pt.period}: ${pt.count}`}>
                  <div className="w-full rounded-t bg-[#2563EB]/80 hover:bg-[#2563EB] transition-colors" style={{ height: `${h}%` }} />
                  <span className="text-[10px] text-[#71717A] truncate w-full text-center">{pt.period.slice(5)}</span>
                </div>
              );
            })}
          </div>
        </section>
      )}
    </div>
  );
};

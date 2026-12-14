import React from 'react';
import { BreakdownRow, RetentionSummary, RevenueAnalyticsSummary } from '../../api/system-admin-revenue-analytics.api';

export interface RevenueAnalyticsPanelProps {
  revenue: RevenueAnalyticsSummary;
  retention: RetentionSummary;
  byPlan: BreakdownRow[];
}

export const RevenueAnalyticsPanel: React.FC<RevenueAnalyticsPanelProps> = ({ revenue, retention, byPlan }) => {
  const fmt = (n: number) => `${revenue.currency} ${n.toLocaleString('en-IN')}`;
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
        {[
          { label: 'Current MRR', value: fmt(revenue.currentMrr), sub: `${revenue.mrrGrowthPercent >= 0 ? '+' : ''}${revenue.mrrGrowthPercent}% MoM` },
          { label: 'Current ARR', value: fmt(revenue.currentArr), sub: `${revenue.activePayingSubscriptions} paying subs` },
          { label: 'Net New MRR', value: fmt(revenue.netNewMrr), sub: `New ${fmt(revenue.newMrr)} · Churn ${fmt(revenue.churnedMrr)}` },
          { label: 'Net Dollar Retention', value: `${retention.netDollarRetentionPercent}%`, sub: `Gross ${retention.grossRetentionPercent}% · Churn ${retention.logoChurnPercent}%` },
        ].map((card) => (
          <div key={card.label} className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
            <p className="text-[11px] font-semibold text-slate-500 uppercase tracking-wide">{card.label}</p>
            <p className="text-xl font-bold text-slate-900 mt-1 font-mono">{card.value}</p>
            <p className="text-[11px] text-slate-500 mt-1">{card.sub}</p>
          </div>
        ))}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3">
          <h2 className="text-sm font-bold text-slate-900">MRR Movement Waterfall</h2>
          <div className="space-y-2 text-xs">
            {[
              { label: 'New Business MRR', val: revenue.newMrr, tone: 'text-emerald-700' },
              { label: 'Expansion MRR', val: revenue.expansionMrr, tone: 'text-blue-700' },
              { label: 'Contraction MRR', val: -revenue.contractionMrr, tone: 'text-amber-700' },
              { label: 'Churned MRR', val: -revenue.churnedMrr, tone: 'text-rose-700' },
            ].map((row) => (
              <div key={row.label} className="flex items-center justify-between py-2 border-b border-slate-100 last:border-0">
                <span className="text-slate-600 font-medium">{row.label}</span>
                <span className={`font-mono font-bold ${row.tone}`}>{fmt(row.val)}</span>
              </div>
            ))}
          </div>
        </div>

        <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3">
          <h2 className="text-sm font-bold text-slate-900">Recurring Revenue by Plan</h2>
          {byPlan.length === 0 ? (
            <p className="text-xs text-slate-400 py-6 text-center">No plan revenue breakdown available for this period.</p>
          ) : (
            <div className="space-y-2 text-xs">
              {byPlan.map((row) => (
                <div key={row.label} className="flex items-center justify-between py-2 border-b border-slate-100 last:border-0">
                  <div>
                    <p className="font-semibold text-slate-900">{row.label}</p>
                    <p className="text-[11px] text-slate-500">{row.count} active subscriptions</p>
                  </div>
                  <span className="font-mono font-bold text-slate-900">{fmt(row.mrr)}</span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

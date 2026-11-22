import React from 'react';
import { ReferralFunnelStage } from '../../types/system-admin-referrals.types';
import { Filter } from 'lucide-react';

interface ReferralAnalyticsFunnelSectionProps {
  funnel: ReferralFunnelStage[];
  distribution: Record<string, number>;
}

export const ReferralAnalyticsFunnelSection: React.FC<ReferralAnalyticsFunnelSectionProps> = ({ funnel, distribution }) => {
  return (
    <div className="space-y-6">
      <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
        <div className="flex items-center gap-2 pb-3 border-b border-slate-100">
          <Filter className="w-5 h-5 text-blue-600" />
          <div>
            <h3 className="text-sm font-bold text-slate-800">End-to-End Referral Conversion Funnel</h3>
            <p className="text-xs text-slate-500">Stage velocity from initial candidate recommendation through cash payout settlement</p>
          </div>
        </div>

        <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
          {(funnel || []).map((stage, idx) => (
            <div key={idx} className="p-4 rounded-xl bg-slate-50 border border-slate-200/70 flex flex-col justify-between">
              <div>
                <span className="text-[10px] font-mono text-slate-400 uppercase">Stage 0{idx + 1}</span>
                <p className="text-xs font-bold text-slate-800 mt-1">{stage.stage}</p>
              </div>
              <div className="mt-4">
                <span className="text-xl font-extrabold text-blue-600">{stage.count}</span>
                <p className="text-[10px] text-slate-500 mt-0.5">{stage.conversionPct}% conversion</p>
              </div>
            </div>
          ))}
        </div>
      </div>

      <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-3">
        <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider">Candidate Status &amp; Source Distribution</h4>
        {Object.keys(distribution || {}).length === 0 ? (
          <p className="text-xs text-slate-400 py-4 text-center">No source channel telemetry recorded for this period.</p>
        ) : (
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            {Object.entries(distribution).map(([source, rawCount]) => {
              const displayVal =
                typeof rawCount === 'object' && rawCount !== null
                  ? (rawCount as any)?.count ?? (rawCount as any)?.percentage ?? 0
                  : rawCount;
              return (
                <div key={source} className="p-3 rounded-xl bg-slate-50 border border-slate-200/60">
                  <span className="text-xs text-slate-500">{source}</span>
                  <p className="text-sm font-bold text-slate-900 mt-1">{String(displayVal)}</p>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
};

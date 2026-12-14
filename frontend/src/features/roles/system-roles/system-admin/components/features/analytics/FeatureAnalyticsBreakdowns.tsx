import React from 'react';
import type {
  TopFeatureMetric,
  DependencyFailureAnalytics,
  EvaluationErrorAnalytics,
  EvaluationEventItem,
} from '../../../types/system-admin-features-diag.types';

interface Props {
  topFeatures: TopFeatureMetric[];
  depFailures: DependencyFailureAnalytics | null;
  errorAnalytics: EvaluationErrorAnalytics | null;
  recentEvents: EvaluationEventItem[];
}

export const FeatureAnalyticsBreakdowns: React.FC<Props> = ({
  topFeatures, depFailures, errorAnalytics, recentEvents,
}) => {
  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
          <div className="p-4 border-b border-slate-100 font-bold text-sm text-slate-800">Top Evaluated Flags</div>
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50/70 text-[10px] uppercase text-slate-500">
                  <th className="py-2.5 px-4">Flag Key</th>
                  <th className="py-2.5 px-4">Evaluations</th>
                  <th className="py-2.5 px-4">Enabled %</th>
                  <th className="py-2.5 px-4">Avg Latency</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {topFeatures.length === 0 ? (
                  <tr><td colSpan={4} className="py-8 text-center text-slate-400">No flag volume recorded.</td></tr>
                ) : topFeatures.map((f) => (
                  <tr key={f.featureKey}>
                    <td className="py-2.5 px-4 font-mono font-bold text-slate-900">{f.featureKey}</td>
                    <td className="py-2.5 px-4 font-mono">{f.totalEvaluations.toLocaleString()}</td>
                    <td className="py-2.5 px-4 font-mono text-emerald-700">{f.enabledPercentage.toFixed(1)}%</td>
                    <td className="py-2.5 px-4 font-mono text-slate-600">{f.averageLatencyMs.toFixed(2)} ms</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-5 space-y-4 text-xs">
          <h3 className="font-bold text-sm text-slate-800">Dependency Blocks &amp; Error Diagnostics</h3>
          <div className="grid grid-cols-2 gap-3">
            <div className="p-3 rounded-xl bg-amber-50 border border-amber-200">
              <div className="text-[10px] font-bold uppercase text-amber-700">Blocked by Dependencies</div>
              <div className="text-xl font-bold font-space-grotesk text-amber-900 mt-0.5">{depFailures?.totalBlockedEvaluations ?? 0}</div>
            </div>
            <div className="p-3 rounded-xl bg-rose-50 border border-rose-200">
              <div className="text-[10px] font-bold uppercase text-rose-700">Total Eval Errors</div>
              <div className="text-xl font-bold font-space-grotesk text-rose-900 mt-0.5">{errorAnalytics?.totalErrors ?? 0}</div>
            </div>
          </div>

          {depFailures?.frequentFailures && depFailures.frequentFailures.length > 0 && (
            <div className="space-y-1.5">
              <div className="text-[10px] font-bold uppercase text-slate-400">Top Blocked Flags</div>
              {depFailures.frequentFailures.slice(0, 4).map((item, idx) => (
                <div key={`${item.featureKey}-${idx}`} className="flex justify-between p-2 rounded-lg bg-slate-50 border border-slate-200/80">
                  <span className="font-mono font-semibold text-slate-800">{item.featureKey}</span>
                  <span className="font-mono text-rose-700">{item.failureCount} blocks</span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
        <div className="p-4 border-b border-slate-100 font-bold text-sm text-slate-800">Recent Evaluation Events</div>
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-[10px] uppercase text-slate-500">
                <th className="py-2.5 px-4">Timestamp</th>
                <th className="py-2.5 px-4">Flag Key</th>
                <th className="py-2.5 px-4">Environment</th>
                <th className="py-2.5 px-4">Outcome</th>
                <th className="py-2.5 px-4">Reason Code</th>
                <th className="py-2.5 px-4">Latency</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {recentEvents.length === 0 ? (
                <tr><td colSpan={6} className="py-8 text-center text-slate-400">No recent evaluation events streamed.</td></tr>
              ) : recentEvents.map((e) => (
                <tr key={e.id || e.eventId}>
                  <td className="py-2.5 px-4 font-mono text-[11px] text-slate-500">{new Date(e.evaluatedAt).toLocaleString()}</td>
                  <td className="py-2.5 px-4 font-mono font-bold text-slate-900">{e.featureKey}</td>
                  <td className="py-2.5 px-4">{e.environmentKey || 'DEFAULT'}</td>
                  <td className="py-2.5 px-4 font-bold">{e.outcome}</td>
                  <td className="py-2.5 px-4 font-mono text-slate-600">{e.reasonCode || '—'}</td>
                  <td className="py-2.5 px-4 font-mono">{e.latencyMs} ms</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

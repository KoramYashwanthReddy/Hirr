import React from 'react';
import { Activity, Zap, Clock, AlertTriangle } from 'lucide-react';
import { FeatureAnalyticsSummary, EvaluationTimeSeriesPoint } from '../../../types/system-admin-features.types';

interface Props {
  summary: FeatureAnalyticsSummary | null;
  timeseries: EvaluationTimeSeriesPoint[];
  loading: boolean;
}

export const FeatureAnalyticsPanel: React.FC<Props> = ({ summary, timeseries, loading }) => {
  const cards = [
    { label: 'TOTAL EVALUATIONS', value: loading ? '…' : (summary?.totalEvaluations ?? 0).toLocaleString(), sub: 'Throughput volume', icon: Activity, color: 'text-blue-600', bg: 'bg-blue-50' },
    { label: 'ENABLED RATIO', value: loading ? '…' : `${(summary?.enabledPercentage ?? 0).toFixed(1)}%`, sub: `${summary?.enabledEvaluations ?? 0} served true`, icon: Zap, color: 'text-emerald-600', bg: 'bg-emerald-50' },
    { label: 'P95 LATENCY', value: loading ? '…' : `${(summary?.p95LatencyMs ?? 0).toFixed(2)} ms`, sub: 'Sub-millisecond resolution', icon: Clock, color: 'text-amber-600', bg: 'bg-amber-50' },
    { label: 'ERROR RATE', value: loading ? '…' : `${(summary?.errorPercentage ?? 0).toFixed(2)}%`, sub: `${summary?.errorEvaluations ?? 0} exceptions handled`, icon: AlertTriangle, color: 'text-rose-600', bg: 'bg-rose-50' },
  ];

  return (
    <div className="space-y-6">
      {/* Metric Cards */}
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

      {/* Telemetry Timeseries Table */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
        <div className="p-5 border-b border-slate-100">
          <h3 className="font-bold text-sm text-slate-900">Recent Evaluation Telemetry Samples</h3>
          <p className="text-xs text-slate-500 mt-0.5">High-frequency evaluation sampling and latency observations</p>
        </div>

        {timeseries.length === 0 ? (
          <div className="p-12 text-center text-slate-400 text-xs">
            No telemetry evaluation events recorded for the selected window.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                  <th className="py-3 px-4">Timestamp</th>
                  <th className="py-3 px-4">Total Evals</th>
                  <th className="py-3 px-4">Enabled (True)</th>
                  <th className="py-3 px-4">Disabled (False)</th>
                  <th className="py-3 px-4">Errors</th>
                  <th className="py-3 px-4 text-right">Avg Latency</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {timeseries.map((pt, idx) => (
                  <tr key={idx} className="hover:bg-slate-50/70 transition-colors">
                    <td className="py-3 px-4 font-mono text-slate-600">{new Date(pt.timestamp).toLocaleTimeString()}</td>
                    <td className="py-3 px-4 font-bold text-slate-900">{pt.totalEvaluations}</td>
                    <td className="py-3 px-4 text-emerald-600 font-semibold">{pt.enabledCount}</td>
                    <td className="py-3 px-4 text-slate-500">{pt.disabledCount}</td>
                    <td className="py-3 px-4 text-rose-600">{pt.errorCount}</td>
                    <td className="py-3 px-4 text-right font-mono text-slate-800">{pt.averageLatencyMs.toFixed(2)} ms</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};

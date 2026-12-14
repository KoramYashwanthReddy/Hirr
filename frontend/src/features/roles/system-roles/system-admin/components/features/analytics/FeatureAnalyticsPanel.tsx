import React from 'react';
import { Activity, BarChart3, Clock, AlertTriangle, CheckCircle2, Ban } from 'lucide-react';
import type { FeatureAnalyticsSummary, EvaluationTimeSeriesPoint } from '../../../types/system-admin-features.types';
import type {
  FeatureAnalyticsHealth,
  TopFeatureMetric,
  DependencyFailureAnalytics,
  EvaluationErrorAnalytics,
  EvaluationEventItem,
} from '../../../types/system-admin-features-diag.types';
import { FeatureAnalyticsChart } from './FeatureAnalyticsChart';
import { FeatureAnalyticsBreakdowns } from './FeatureAnalyticsBreakdowns';

interface Props {
  summary: FeatureAnalyticsSummary | null;
  timeseries: EvaluationTimeSeriesPoint[];
  health: FeatureAnalyticsHealth | null;
  topFeatures: TopFeatureMetric[];
  depFailures: DependencyFailureAnalytics | null;
  errorAnalytics: EvaluationErrorAnalytics | null;
  recentEvents: EvaluationEventItem[];
  loading: boolean;
}

export const FeatureAnalyticsPanel: React.FC<Props> = ({
  summary, timeseries, health, topFeatures, depFailures, errorAnalytics, recentEvents, loading,
}) => {
  const kpis = [
    { label: 'TOTAL EVALUATIONS', value: loading ? '…' : (summary?.totalEvaluations ?? 0).toLocaleString(), sub: 'In selected window', icon: Activity, color: 'text-blue-600', bg: 'bg-blue-50' },
    { label: 'ENABLED RATIO', value: loading ? '…' : `${(summary?.enabledPercentage ?? 0).toFixed(1)}%`, sub: `${summary?.enabledEvaluations ?? 0} enabled`, icon: CheckCircle2, color: 'text-emerald-600', bg: 'bg-emerald-50' },
    { label: 'DISABLED OUTCOMES', value: loading ? '…' : (summary?.disabledEvaluations ?? 0).toLocaleString(), sub: `${(summary?.disabledPercentage ?? 0).toFixed(1)}% disabled`, icon: Ban, color: 'text-slate-600', bg: 'bg-slate-100' },
    { label: 'DEP. BLOCKS', value: loading ? '…' : (summary?.dependencyFailureEvaluations ?? 0).toLocaleString(), sub: 'Blocked by prerequisite', icon: BarChart3, color: 'text-amber-600', bg: 'bg-amber-50' },
    { label: 'P95 LATENCY', value: loading ? '…' : `${(summary?.p95LatencyMs ?? 0).toFixed(2)} ms`, sub: `Avg ${(summary?.averageLatencyMs ?? 0).toFixed(2)} ms`, icon: Clock, color: 'text-indigo-600', bg: 'bg-indigo-50' },
    { label: 'ERROR RATE', value: loading ? '…' : `${(summary?.errorPercentage ?? 0).toFixed(2)}%`, sub: `${summary?.errorEvaluations ?? 0} failures`, icon: AlertTriangle, color: 'text-rose-600', bg: 'bg-rose-50' },
  ];

  return (
    <div className="space-y-6">
      {health && (
        <div className="px-4 py-2.5 rounded-xl border border-slate-200 bg-white flex flex-wrap items-center justify-between gap-3 text-xs">
          <div className="flex items-center gap-2">
            <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${health.status === 'HEALTHY' ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-amber-50 text-amber-700 border-amber-200'}`}>
              PIPELINE {health.status}
            </span>
            <span className="text-slate-600">Buffer Queue: <strong className="font-mono">{health.bufferQueueSize}/{health.bufferQueueCapacity}</strong></span>
          </div>
          <span className="text-slate-500 font-mono">Dropped Events: {health.droppedEventsCount}</span>
        </div>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-4">
        {kpis.map((k) => {
          const Icon = k.icon;
          return (
            <div key={k.label} className="p-4 rounded-2xl border border-slate-200/90 bg-white shadow-xs flex flex-col gap-2">
              <div className="flex items-center justify-between">
                <span className="text-[10px] font-bold text-slate-500 uppercase tracking-wider">{k.label}</span>
                <div className={`p-1.5 rounded-lg ${k.bg} ${k.color}`}><Icon className="w-3.5 h-3.5" /></div>
              </div>
              <div className="text-2xl font-bold font-space-grotesk tracking-tight text-slate-900">{k.value}</div>
              <div className="text-[11px] text-slate-500">{k.sub}</div>
            </div>
          );
        })}
      </div>

      <FeatureAnalyticsChart timeseries={timeseries} />
      <FeatureAnalyticsBreakdowns topFeatures={topFeatures} depFailures={depFailures} errorAnalytics={errorAnalytics} recentEvents={recentEvents} />
    </div>
  );
};

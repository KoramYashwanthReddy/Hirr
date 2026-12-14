import React from 'react';
import type { EvaluationTimeSeriesPoint } from '../../../types/system-admin-features.types';

export const FeatureAnalyticsChart: React.FC<{ timeseries: EvaluationTimeSeriesPoint[] }> = ({ timeseries }) => {
  if (timeseries.length < 2) {
    return (
      <div className="p-6 bg-white rounded-2xl border border-slate-200/90 shadow-xs text-center text-xs text-slate-400">
        Need at least 2 telemetry buckets to plot evaluation trend curves.
      </div>
    );
  }

  const width = 720;
  const height = 180;
  const pad = 20;
  const maxVal = Math.max(1, ...timeseries.map((p) => Math.max(p.totalEvaluations, p.enabledCount, p.disabledCount, p.errorCount)));

  const buildPath = (getter: (p: EvaluationTimeSeriesPoint) => number) =>
    timeseries
      .map((p, idx) => {
        const x = pad + (idx / Math.max(1, timeseries.length - 1)) * (width - pad * 2);
        const y = height - pad - (getter(p) / maxVal) * (height - pad * 2);
        return `${idx === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(1)}`;
      })
      .join(' ');

  return (
    <div className="p-5 bg-white rounded-2xl border border-slate-200/90 shadow-xs space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="font-bold text-sm text-slate-800">Evaluation Volume Trend</h3>
        <div className="flex items-center gap-4 text-[11px] font-semibold">
          <span className="inline-flex items-center gap-1.5 text-blue-600"><span className="w-2.5 h-2.5 rounded-full bg-blue-600" />Total</span>
          <span className="inline-flex items-center gap-1.5 text-emerald-600"><span className="w-2.5 h-2.5 rounded-full bg-emerald-600" />Enabled</span>
          <span className="inline-flex items-center gap-1.5 text-slate-500"><span className="w-2.5 h-2.5 rounded-full bg-slate-400" />Disabled</span>
          <span className="inline-flex items-center gap-1.5 text-rose-600"><span className="w-2.5 h-2.5 rounded-full bg-rose-600" />Errors</span>
        </div>
      </div>
      <svg viewBox={`0 0 ${width} ${height}`} className="w-full h-44 overflow-visible" role="img" aria-label="Feature evaluation trend chart">
        <path d={buildPath((p) => p.totalEvaluations)} fill="none" stroke="#2563eb" strokeWidth={2.2} />
        <path d={buildPath((p) => p.enabledCount)} fill="none" stroke="#10b981" strokeWidth={1.8} />
        <path d={buildPath((p) => p.disabledCount)} fill="none" stroke="#94a3b8" strokeWidth={1.6} strokeDasharray="4 3" />
        <path d={buildPath((p) => p.errorCount)} fill="none" stroke="#e11d48" strokeWidth={1.8} />
      </svg>
    </div>
  );
};

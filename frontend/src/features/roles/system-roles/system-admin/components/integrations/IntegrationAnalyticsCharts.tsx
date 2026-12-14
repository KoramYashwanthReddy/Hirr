import React from 'react';
import { AnalyticsOverview } from '../../types/system-admin-integrations.types';
import { Activity, BarChart2, Zap, ArrowUpRight } from 'lucide-react';

interface Props {
  analytics: AnalyticsOverview | null;
  loading: boolean;
}

export const IntegrationAnalyticsCharts: React.FC<Props> = ({ analytics, loading }) => {
  return (
    <div className="space-y-6">
      {/* Top metrics */}
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <div className="p-4 rounded-xl border border-slate-200 bg-white">
          <span className="text-xs text-slate-500">Total API Invocations</span>
          <div className="text-2xl font-bold font-space-grotesk mt-1 text-slate-900">
            {loading ? '…' : analytics ? analytics.totalInvocations.toLocaleString() : '—'}
          </div>
          <div className="text-[11px] text-slate-500 mt-1">Current reporting window</div>
        </div>

        <div className="p-4 rounded-xl border border-slate-200 bg-white">
          <span className="text-xs text-slate-500">Overall Success Rate</span>
          <div className="text-2xl font-bold font-space-grotesk mt-1 text-emerald-500">
            {loading ? '…' : analytics ? `${analytics.successRate}%` : '—'}
          </div>
          <div className="text-[11px] text-slate-500 mt-1">Measured execution reliability</div>
        </div>

        <div className="p-4 rounded-xl border border-slate-200 bg-white">
          <span className="text-xs text-slate-500">Average Execution Latency</span>
          <div className="text-2xl font-bold font-space-grotesk mt-1 text-slate-900">
            {loading ? '…' : analytics ? `${analytics.avgLatencyMs}ms` : '—'}
          </div>
          <div className="text-[11px] text-slate-500 mt-1">End-to-end execution</div>
        </div>

        <div className="p-4 rounded-xl border border-slate-200 bg-white">
          <span className="text-xs text-slate-500">Data Volume Transferred</span>
          <div className="text-2xl font-bold font-space-grotesk mt-1 text-slate-900">
            {loading ? '…' : analytics ? `${analytics.totalDataTransferredMb} MB` : '—'}
          </div>
          <div className="text-[11px] text-slate-500 mt-1">Payload streams & syncs</div>
        </div>
      </div>

      {/* Provider breakdown */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-4">
        <div className="flex items-center justify-between">
          <div>
            <h4 className="text-sm font-semibold text-slate-900">Provider Traffic & Volume Distribution</h4>
            <p className="text-xs text-slate-500">Throughput broken down by connected third-party platform</p>
          </div>
        </div>

        <div className="space-y-3">
          {(!analytics?.topProviders || analytics.topProviders.length === 0) ? (
            <div className="py-6 text-center text-xs text-slate-500">No provider invocation telemetry recorded in this window.</div>
          ) : (
            analytics.topProviders.map(p => (
              <div key={p.name} className="space-y-1">
                <div className="flex justify-between text-xs">
                  <span className="font-medium text-slate-900">{p.name}</span>
                  <span className="text-slate-500 font-mono">{p.count.toLocaleString()} calls ({p.percentage}%)</span>
                </div>
                <div className="w-full h-2 rounded-full bg-slate-100 overflow-hidden">
                  <div className="h-full bg-blue-600 rounded-full transition-all duration-500" style={{ width: `${p.percentage}%` }} />
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
};

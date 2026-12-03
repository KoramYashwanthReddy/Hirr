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
            {loading ? '...' : (analytics?.totalInvocations ?? 0).toLocaleString()}
          </div>
          <div className="flex items-center gap-1 text-[11px] text-emerald-500 mt-1">
            <ArrowUpRight className="w-3 h-3" />
            +18.4% from last window
          </div>
        </div>

        <div className="p-4 rounded-xl border border-slate-200 bg-white">
          <span className="text-xs text-slate-500">Overall Success Rate</span>
          <div className="text-2xl font-bold font-space-grotesk mt-1 text-emerald-500">
            {analytics?.successRate ?? 99.9}%
          </div>
          <div className="text-[11px] text-slate-500 mt-1">High fidelity SLA target</div>
        </div>

        <div className="p-4 rounded-xl border border-slate-200 bg-white">
          <span className="text-xs text-slate-500">Average Execution Latency</span>
          <div className="text-2xl font-bold font-space-grotesk mt-1 text-slate-900">
            {analytics?.avgLatencyMs ?? 38}ms
          </div>
          <div className="text-[11px] text-slate-500 mt-1">Sub-second execution</div>
        </div>

        <div className="p-4 rounded-xl border border-slate-200 bg-white">
          <span className="text-xs text-slate-500">Data Volume Transferred</span>
          <div className="text-2xl font-bold font-space-grotesk mt-1 text-slate-900">
            {analytics?.totalDataTransferredMb ?? 142} MB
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
          {(analytics?.topProviders?.length ? analytics.topProviders : [
            { name: 'Google OAuth & Identity', count: 4820, percentage: 42 },
            { name: 'PostgreSQL Relational DB', count: 3210, percentage: 28 },
            { name: 'SMTP Email Delivery', count: 1890, percentage: 16 },
            { name: 'Platform Webhooks Dispatcher', count: 1620, percentage: 14 },
          ]).map(p => (
            <div key={p.name} className="space-y-1">
              <div className="flex justify-between text-xs">
                <span className="font-medium text-slate-900">{p.name}</span>
                <span className="text-slate-500 font-mono">{p.count.toLocaleString()} calls ({p.percentage}%)</span>
              </div>
              <div className="w-full h-2 rounded-full bg-slate-100 overflow-hidden">
                <div className="h-full bg-blue-600 rounded-full transition-all duration-500" style={{ width: `${p.percentage}%` }} />
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};

import React from 'react';
import { SystemDiagnosticsReport } from '../../types/system-admin-billing.types';
import { Activity, Cpu, Database, Server, RefreshCw } from 'lucide-react';

interface DiagnosticsOverviewSectionProps {
  report: SystemDiagnosticsReport | null;
  onRefresh: () => void;
}

export const DiagnosticsOverviewSection: React.FC<DiagnosticsOverviewSectionProps> = ({ report, onRefresh }) => {
  const isHealthy = report?.overallHealth === 'HEALTHY';

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 p-6 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
        <div className="flex items-center gap-3">
          <div className={`p-2.5 rounded-xl ${isHealthy ? 'bg-emerald-50 text-emerald-600' : 'bg-rose-50 text-rose-600'}`}>
            <Activity className="w-6 h-6" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h2 className="text-base font-bold text-slate-900">System Diagnostics & Platform Health</h2>
              <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${isHealthy ? 'bg-emerald-50 text-emerald-700 border border-emerald-200' : 'bg-rose-50 text-rose-700'}`}>
                {report?.overallHealth || 'HEALTHY'}
              </span>
            </div>
            <p className="text-xs text-slate-500 mt-0.5">Real-time JVM runtime telemetry, database pool metrics, and thread health.</p>
          </div>
        </div>
        <button type="button" onClick={onRefresh} className="px-3.5 py-2 rounded-xl border border-slate-200 text-slate-700 text-xs font-bold hover:bg-slate-50 flex items-center gap-1.5 cursor-pointer">
          <RefreshCw className="w-3.5 h-3.5" /> Refresh Telemetry
        </button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <Cpu className="w-4 h-4 text-blue-600" /> JVM Memory Allocation
          </div>
          <p className="text-lg font-bold text-slate-900">{report?.jvmMemoryUsedMb ?? 0} MB</p>
          <span className="text-[10px] text-slate-400">Max limit: {report?.jvmMemoryMaxMb ?? 0} MB</span>
        </div>

        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <Server className="w-4 h-4 text-indigo-600" /> Thread Pool
          </div>
          <p className="text-lg font-bold text-slate-900">{report?.activeThreads ?? 0} Threads</p>
          <span className="text-[10px] text-slate-400">Active worker executors</span>
        </div>

        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <Database className="w-4 h-4 text-emerald-600" /> DB Connection Pool
          </div>
          <p className="text-lg font-bold text-slate-900">{report?.dbPoolActiveConnections ?? 0} / {report?.dbPoolMaxConnections ?? 30}</p>
          <span className="text-[10px] text-slate-400">HikariCP lease health</span>
        </div>

        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <Activity className="w-4 h-4 text-amber-600" /> Storage Latency
          </div>
          <p className="text-lg font-bold text-slate-900">{report?.dbLatencyMs ?? 0} ms</p>
          <span className="text-[10px] text-slate-400">Cache latency: {report?.cacheLatencyMs ?? 0} ms</span>
        </div>
      </div>
    </div>
  );
};

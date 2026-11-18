import React from 'react';
import { Cpu, HardDrive, Database, Zap } from 'lucide-react';
import { SystemClusterMetrics } from '../types/system-admin.types';
import { systemAdminStyles } from '../styles/system-admin.styles';

interface ClusterMetricsCardProps {
  metrics: SystemClusterMetrics;
}

export const ClusterMetricsCard: React.FC<ClusterMetricsCardProps> = ({ metrics }) => {
  const heapPct = Math.round((metrics.jvmHeapUsedMb / metrics.jvmHeapMaxMb) * 100);

  return (
    <div className={systemAdminStyles.card}>
      <div className={systemAdminStyles.cardHeader}>
        <div>
          <h2 className={systemAdminStyles.cardTitle}>
            <Cpu className="w-4 h-4 text-sky-600" />
            <span>Virtual Machine &amp; Compute Telemetry</span>
          </h2>
          <p className={systemAdminStyles.cardSubtitle}>
            JVM memory allocations, CPU runtime bounds, and Redis latency
          </p>
        </div>
        <span className={systemAdminStyles.badgeNeutral}>
          {metrics.activeNodes} Nodes Active
        </span>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
        {/* JVM Heap Usage */}
        <div className="p-4 rounded-xl bg-slate-50 border border-slate-100 space-y-2">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-700">
            <span className="flex items-center gap-1.5">
              <HardDrive className="w-3.5 h-3.5 text-indigo-500" />
              <span>JVM Heap Memory</span>
            </span>
            <span className="font-mono text-indigo-700">
              {metrics.jvmHeapUsedMb}MB / {metrics.jvmHeapMaxMb}MB ({heapPct}%)
            </span>
          </div>
          <div className="w-full h-2 bg-slate-200 rounded-full overflow-hidden">
            <div
              className={`h-full rounded-full transition-all duration-500 ${
                heapPct > 80 ? 'bg-rose-500' : heapPct > 60 ? 'bg-amber-500' : 'bg-indigo-600'
              }`}
              style={{ width: `${heapPct}%` }}
            />
          </div>
        </div>

        {/* Node CPU Utilization */}
        <div className="p-4 rounded-xl bg-slate-50 border border-slate-100 space-y-2">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-700">
            <span className="flex items-center gap-1.5">
              <Cpu className="w-3.5 h-3.5 text-emerald-500" />
              <span>Node CPU Utilization</span>
            </span>
            <span className="font-mono text-emerald-700">{metrics.cpuUsagePct}%</span>
          </div>
          <div className="w-full h-2 bg-slate-200 rounded-full overflow-hidden">
            <div
              className="h-full bg-emerald-500 rounded-full transition-all duration-500"
              style={{ width: `${metrics.cpuUsagePct}%` }}
            />
          </div>
        </div>

        {/* Redis Cache Performance */}
        <div className="p-4 rounded-xl bg-slate-50 border border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="p-2 bg-sky-100 text-sky-700 rounded-lg">
              <Zap className="w-4 h-4" />
            </div>
            <div>
              <div className="text-xs font-semibold text-slate-800">Redis Cache Hit Ratio</div>
              <div className="text-xs text-slate-500">Latency: {metrics.redisLatencyMs}ms avg</div>
            </div>
          </div>
          <span className="text-sm font-bold font-mono text-sky-700">
            {metrics.cacheHitRatioPct}%
          </span>
        </div>

        {/* HikariCP Connection Pool */}
        <div className="p-4 rounded-xl bg-slate-50 border border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="p-2 bg-emerald-100 text-emerald-700 rounded-lg">
              <Database className="w-4 h-4" />
            </div>
            <div>
              <div className="text-xs font-semibold text-slate-800">HikariCP Connection Pool</div>
              <div className="text-xs text-slate-500">PostgreSQL Primary Read/Write</div>
            </div>
          </div>
          <span className="text-xs font-mono font-semibold text-slate-700 bg-white px-2 py-1 rounded border border-slate-200">
            {metrics.hikariActiveConnections} Active / {metrics.hikariIdleConnections} Idle
          </span>
        </div>
      </div>
    </div>
  );
};

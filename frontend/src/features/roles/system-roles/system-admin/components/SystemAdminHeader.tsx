import React from 'react';
import { Server, RefreshCw, CheckCircle2, AlertTriangle, ShieldCheck } from 'lucide-react';
import { SystemClusterMetrics } from '../types/system-admin.types';
import { systemAdminStyles } from '../styles/system-admin.styles';

interface SystemAdminHeaderProps {
  metrics: SystemClusterMetrics;
  isLoading: boolean;
  onRefresh: () => void;
}

export const SystemAdminHeader: React.FC<SystemAdminHeaderProps> = ({
  metrics,
  isLoading,
  onRefresh,
}) => {
  const isHealthy = metrics.clusterStatus === 'HEALTHY';

  return (
    <div className={systemAdminStyles.headerBanner}>
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-sky-400">
            <Server className="w-4 h-4" />
            <span>Infrastructure &amp; Cluster Operations</span>
            <span className="text-slate-400">&bull;</span>
            <span className="text-slate-300">Role: SYSTEM_ADMIN</span>
          </div>

          <h1 className="text-2xl font-bold font-display tracking-tight text-white mt-1.5 flex items-center gap-3">
            <span>Production Cluster Infrastructure</span>
            <span
              className={`inline-flex items-center gap-1 px-3 py-1 rounded-full text-xs font-semibold ${
                isHealthy
                  ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-400/30'
                  : 'bg-amber-500/20 text-amber-300 border border-amber-400/30'
              }`}
            >
              {isHealthy ? <CheckCircle2 className="w-3.5 h-3.5" /> : <AlertTriangle className="w-3.5 h-3.5" />}
              <span>{metrics.clusterStatus}</span>
            </span>
          </h1>

          <p className="text-xs text-slate-300 mt-1.5 max-w-2xl leading-relaxed">
            Active nodes: {metrics.activeNodes}/{metrics.totalNodes} &bull; System Uptime: {metrics.uptimeFormatted} &bull;
            Zero unhandled cluster exceptions. Direct runtime telemetry wired to Spring Boot Actuator and Prometheus.
          </p>
        </div>

        <div className="flex items-center gap-3 self-end md:self-center">
          <div className="hidden sm:flex items-center gap-1.5 text-xs text-slate-300 bg-white/10 px-3 py-1.5 rounded-lg border border-white/10">
            <ShieldCheck className="w-3.5 h-3.5 text-sky-400" />
            <span>Zero-Downtime Hot-Reload</span>
          </div>

          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/20 text-white border border-white/20 transition-all cursor-pointer disabled:opacity-50"
            title="Refresh Cluster Metrics"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-sky-400 ${isLoading ? 'animate-spin' : ''}`} />
            <span>{isLoading ? 'Syncing...' : 'Sync Telemetry'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};

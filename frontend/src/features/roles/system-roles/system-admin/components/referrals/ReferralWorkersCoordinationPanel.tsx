import React from 'react';
import { WorkerTaskLease, WorkerLeaseMetrics, WorkerExecutionSummary } from '../../types/system-admin-referrals.types';
import { Cpu, RefreshCw, Play, ShieldAlert, CheckCircle2 } from 'lucide-react';

interface ReferralWorkersCoordinationPanelProps {
  metrics: WorkerLeaseMetrics | null;
  leases: WorkerTaskLease[];
  lastSweepResult: WorkerExecutionSummary | null;
  onRecover: () => void;
  onMaturationSweep: () => void;
  onExpirationSweep: () => void;
}

export const ReferralWorkersCoordinationPanel: React.FC<ReferralWorkersCoordinationPanelProps> = ({
  metrics,
  leases,
  lastSweepResult,
  onRecover,
  onMaturationSweep,
  onExpirationSweep,
}) => {
  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <div className="p-4 bg-white rounded-xl border border-slate-200/80 shadow-xs">
          <div className="text-xs text-slate-500 font-medium">Active Distributed Leases</div>
          <div className="text-2xl font-bold text-slate-900 mt-1">{metrics?.totalActiveLeases ?? 0}</div>
        </div>
        <div className="p-4 bg-white rounded-xl border border-slate-200/80 shadow-xs">
          <div className="text-xs text-amber-600 font-medium">Stale Leases Detected</div>
          <div className="text-2xl font-bold text-amber-600 mt-1">{metrics?.staleLeaseCount ?? 0}</div>
        </div>
        <div className="p-4 bg-white rounded-xl border border-slate-200/80 shadow-xs">
          <div className="text-xs text-slate-500 font-medium">Completed Tasks (1h)</div>
          <div className="text-2xl font-bold text-slate-900 mt-1">{metrics?.completedTasksLastHour ?? 0}</div>
        </div>
        <div className="p-4 bg-white rounded-xl border border-slate-200/80 shadow-xs">
          <div className="text-xs text-emerald-600 font-medium flex items-center gap-1">
            <CheckCircle2 className="w-3.5 h-3.5" /> Coordinator Health
          </div>
          <div className="text-sm font-bold text-emerald-700 mt-1 uppercase">
            {metrics?.healthStatus || 'HEALTHY'}
          </div>
        </div>
      </div>

      <div className="p-4 bg-slate-50 rounded-xl border border-slate-200/80 flex flex-wrap items-center justify-between gap-3">
        <div className="text-xs text-slate-600">
          <span className="font-semibold text-slate-800">Operational Sweeps &amp; Recovery:</span> Execute on-demand background sweeps or recover dead worker leases.
        </div>
        <div className="flex items-center gap-2">
          <button
            onClick={onRecover}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-amber-800 bg-amber-100/80 hover:bg-amber-200/80 rounded-lg transition-colors"
          >
            <ShieldAlert className="w-3.5 h-3.5" /> Recover Stale Leases
          </button>
          <button
            onClick={onMaturationSweep}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-blue-700 bg-blue-50 hover:bg-blue-100 rounded-lg transition-colors"
          >
            <Play className="w-3.5 h-3.5" /> Maturation Sweep
          </button>
          <button
            onClick={onExpirationSweep}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-700 bg-white border border-slate-200 hover:bg-slate-50 rounded-lg transition-colors"
          >
            <RefreshCw className="w-3.5 h-3.5" /> Expiration Sweep
          </button>
        </div>
      </div>

      {lastSweepResult && (
        <div className="p-3 bg-emerald-50/80 rounded-lg border border-emerald-200 text-xs text-emerald-800 flex items-center justify-between">
          <span>
            <strong>Last Sweep Execution:</strong> {lastSweepResult.sweepType} processed {lastSweepResult.processedRecords} records ({lastSweepResult.durationMs}ms)
          </span>
          <span className="font-semibold">{lastSweepResult.executionStatus}</span>
        </div>
      )}

      <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
        <div className="flex items-center gap-2 pb-3 border-b border-slate-100">
          <Cpu className="w-5 h-5 text-indigo-600" />
          <div>
            <h3 className="text-sm font-bold text-slate-800">Active Distributed Task Leases</h3>
            <p className="text-xs text-slate-500">Live heartbeat telemetry for asynchronous credit lifecycles</p>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase font-semibold">
                <th className="py-2.5 px-3">Worker Type</th>
                <th className="py-2.5 px-3">Holder Instance</th>
                <th className="py-2.5 px-3">Status</th>
                <th className="py-2.5 px-3">Acquired At</th>
                <th className="py-2.5 px-3">Last Heartbeat</th>
                <th className="py-2.5 px-3">Expires At</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-slate-700">
              {leases.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-8 text-center text-slate-400">
                    No active distributed leases detected.
                  </td>
                </tr>
              ) : (
                leases.map((l) => (
                  <tr key={l.id} className="hover:bg-slate-50/50">
                    <td className="py-2.5 px-3 font-semibold text-slate-900">{l.workerType}</td>
                    <td className="py-2.5 px-3 font-mono text-slate-600">{l.holderInstanceId}</td>
                    <td className="py-2.5 px-3">
                      <span className="inline-flex px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                        {l.status}
                      </span>
                    </td>
                    <td className="py-2.5 px-3 text-slate-500">{new Date(l.acquiredAt).toLocaleTimeString()}</td>
                    <td className="py-2.5 px-3 text-slate-500">{new Date(l.lastHeartbeatAt).toLocaleTimeString()}</td>
                    <td className="py-2.5 px-3 text-slate-500">{new Date(l.expiresAt).toLocaleTimeString()}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

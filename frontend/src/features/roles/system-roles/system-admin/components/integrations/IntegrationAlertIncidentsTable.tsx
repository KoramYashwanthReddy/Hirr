import React from 'react';
import { AlertIncident, AlertSummaryMetrics, AlertRule } from '../../types/system-admin-integrations.types';
import { AlertTriangle, CheckCircle2, ShieldAlert, Check, X } from 'lucide-react';

interface Props {
  metrics: AlertSummaryMetrics | null;
  incidents: AlertIncident[];
  rules: AlertRule[];
  onAcknowledge: (id: number) => Promise<unknown>;
  onResolve: (id: number) => Promise<unknown>;
  onToggleRule: (id: number) => Promise<unknown>;
  loading: boolean;
}

export const IntegrationAlertIncidentsTable: React.FC<Props> = ({
  metrics,
  incidents,
  rules,
  onAcknowledge,
  onResolve,
  onToggleRule,
  loading,
}) => {
  return (
    <div className="space-y-6">
      {/* Alert KPIs */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <div className="p-3 rounded-lg border border-slate-100 bg-white">
          <div className="text-[11px] text-slate-500 font-medium">Active Incidents</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-slate-900">{metrics?.totalIncidents ?? 0}</div>
        </div>
        <div className="p-3 rounded-lg border border-slate-100 bg-white">
          <div className="text-[11px] text-slate-500 font-medium">Critical Breaches</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-destructive">{metrics?.criticalCount ?? 0}</div>
        </div>
        <div className="p-3 rounded-lg border border-slate-100 bg-white">
          <div className="text-[11px] text-slate-500 font-medium">Unacknowledged</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-amber-500">{metrics?.unacknowledgedCount ?? 0}</div>
        </div>
        <div className="p-3 rounded-lg border border-slate-100 bg-white">
          <div className="text-[11px] text-slate-500 font-medium">MTTR (Mean Time to Resolve)</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-emerald-500">
            {metrics?.mttrMinutes != null ? `${metrics.mttrMinutes}m` : '—'}
          </div>
        </div>
      </div>

      {/* Incidents Table */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
        <h4 className="text-sm font-semibold text-slate-900">Incident Queue & Anomaly Alerts</h4>
        <div className="overflow-x-auto rounded-lg border border-slate-100">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-100/40 border-b border-slate-100 text-slate-500 uppercase text-[10px] font-semibold">
              <tr>
                <th className="py-2.5 px-3">Severity</th>
                <th className="py-2.5 px-3">Title / Component</th>
                <th className="py-2.5 px-3">Status</th>
                <th className="py-2.5 px-3">Triggered At</th>
                <th className="py-2.5 px-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border/20">
              {loading ? (
                <tr><td colSpan={5} className="py-6 text-center text-slate-500 animate-pulse">Loading alerts...</td></tr>
              ) : incidents.length === 0 ? (
                <tr><td colSpan={5} className="py-6 text-center text-slate-500">Zero active alerts (all systems operating nominally).</td></tr>
              ) : (
                incidents.map(inc => (
                  <tr key={inc.id} className="hover:bg-slate-50/20 transition">
                    <td className="py-2.5 px-3">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                        inc.severity === 'CRITICAL' ? 'bg-destructive/10 text-destructive' : 'bg-amber-500/10 text-amber-500'
                      }`}>
                        {inc.severity}
                      </span>
                    </td>
                    <td className="py-2.5 px-3">
                      <div className="font-semibold text-slate-900">{inc.title}</div>
                      <div className="text-[10px] text-slate-500 font-mono">{inc.component}</div>
                    </td>
                    <td className="py-2.5 px-3 text-slate-500">{inc.status}</td>
                    <td className="py-2.5 px-3 text-slate-500">{new Date(inc.triggeredAt).toLocaleTimeString()}</td>
                    <td className="py-2.5 px-3 text-right space-x-1.5">
                      {inc.status === 'ACTIVE' && (
                        <button
                          onClick={() => onAcknowledge(inc.id)}
                          className="px-2 py-1 text-[11px] rounded bg-secondary hover:bg-secondary/80 text-slate-900 border border-slate-100"
                        >
                          Ack
                        </button>
                      )}
                      {inc.status !== 'RESOLVED' && (
                        <button
                          onClick={() => onResolve(inc.id)}
                          className="px-2 py-1 text-[11px] rounded bg-emerald-500/10 hover:bg-emerald-500/20 text-emerald-500 border border-emerald-500/20"
                        >
                          Resolve
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Alert Rules Table */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
        <div className="flex items-center justify-between">
          <h4 className="text-sm font-semibold text-slate-900">Configured Alert Threshold Rules ({rules.length})</h4>
        </div>
        <div className="overflow-x-auto rounded-lg border border-slate-100">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-100/40 border-b border-slate-100 text-slate-500 uppercase text-[10px] font-semibold">
              <tr>
                <th className="py-2.5 px-3">Rule Name</th>
                <th className="py-2.5 px-3">Metric / Condition</th>
                <th className="py-2.5 px-3">Severity</th>
                <th className="py-2.5 px-3">State</th>
                <th className="py-2.5 px-3 text-right">Toggle</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border/20">
              {rules.length === 0 ? (
                <tr><td colSpan={5} className="py-6 text-center text-slate-500">No alert rules configured.</td></tr>
              ) : (
                rules.map((r) => (
                  <tr key={r.id} className="hover:bg-slate-50/20 transition">
                    <td className="py-2.5 px-3 font-semibold text-slate-900">{r.name}</td>
                    <td className="py-2.5 px-3 font-mono text-[11px] text-slate-500">{r.metric} {r.operator} {r.threshold}</td>
                    <td className="py-2.5 px-3 text-slate-600">{r.severity}</td>
                    <td className="py-2.5 px-3">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${r.enabled ? 'bg-emerald-500/10 text-emerald-600' : 'bg-slate-200 text-slate-600'}`}>
                        {r.enabled ? 'ENABLED' : 'DISABLED'}
                      </span>
                    </td>
                    <td className="py-2.5 px-3 text-right">
                      <button
                        type="button"
                        onClick={() => void onToggleRule(r.id)}
                        className="px-2.5 py-1 text-[11px] rounded bg-slate-100 hover:bg-slate-200 text-slate-800 border border-slate-200 cursor-pointer"
                      >
                        {r.enabled ? 'Disable' : 'Enable'}
                      </button>
                    </td>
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

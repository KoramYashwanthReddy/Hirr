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
        <div className="p-3 rounded-lg border border-border/30 bg-card/60">
          <div className="text-[11px] text-muted-foreground font-medium">Active Incidents</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-foreground">{metrics?.totalIncidents ?? 0}</div>
        </div>
        <div className="p-3 rounded-lg border border-border/30 bg-card/60">
          <div className="text-[11px] text-muted-foreground font-medium">Critical Breaches</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-destructive">{metrics?.criticalCount ?? 0}</div>
        </div>
        <div className="p-3 rounded-lg border border-border/30 bg-card/60">
          <div className="text-[11px] text-muted-foreground font-medium">Unacknowledged</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-amber-500">{metrics?.unacknowledgedCount ?? 0}</div>
        </div>
        <div className="p-3 rounded-lg border border-border/30 bg-card/60">
          <div className="text-[11px] text-muted-foreground font-medium">MTTR (Mean Time to Resolve)</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-emerald-500">{metrics?.mttrMinutes ?? 4.2}m</div>
        </div>
      </div>

      {/* Incidents Table */}
      <div className="rounded-xl border border-border/40 bg-card/60 p-5 space-y-3">
        <h4 className="text-sm font-semibold text-foreground">Incident Queue & Anomaly Alerts</h4>
        <div className="overflow-x-auto rounded-lg border border-border/30">
          <table className="w-full text-left text-xs">
            <thead className="bg-muted/40 border-b border-border/30 text-muted-foreground uppercase text-[10px] font-semibold">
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
                <tr><td colSpan={5} className="py-6 text-center text-muted-foreground animate-pulse">Loading alerts...</td></tr>
              ) : incidents.length === 0 ? (
                <tr><td colSpan={5} className="py-6 text-center text-muted-foreground">Zero active alerts (all systems operating nominally).</td></tr>
              ) : (
                incidents.map(inc => (
                  <tr key={inc.id} className="hover:bg-muted/20 transition">
                    <td className="py-2.5 px-3">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                        inc.severity === 'CRITICAL' ? 'bg-destructive/10 text-destructive' : 'bg-amber-500/10 text-amber-500'
                      }`}>
                        {inc.severity}
                      </span>
                    </td>
                    <td className="py-2.5 px-3">
                      <div className="font-semibold text-foreground">{inc.title}</div>
                      <div className="text-[10px] text-muted-foreground font-mono">{inc.component}</div>
                    </td>
                    <td className="py-2.5 px-3 text-muted-foreground">{inc.status}</td>
                    <td className="py-2.5 px-3 text-muted-foreground">{new Date(inc.triggeredAt).toLocaleTimeString()}</td>
                    <td className="py-2.5 px-3 text-right space-x-1.5">
                      {inc.status === 'ACTIVE' && (
                        <button
                          onClick={() => onAcknowledge(inc.id)}
                          className="px-2 py-1 text-[11px] rounded bg-secondary hover:bg-secondary/80 text-foreground border border-border/30"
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
    </div>
  );
};

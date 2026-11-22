import React from 'react';
import { ReadinessOverview, IntegrationFinding } from '../../types/system-admin-integrations.types';
import { ShieldCheck, AlertCircle, Play, RefreshCw, CheckCircle2 } from 'lucide-react';

interface Props {
  readiness: ReadinessOverview | null;
  findings: IntegrationFinding[];
  onRunAudit: () => Promise<unknown>;
  auditing: boolean;
  loading: boolean;
}

export const IntegrationReadinessAuditPanel: React.FC<Props> = ({
  readiness,
  findings,
  onRunAudit,
  auditing,
  loading,
}) => {
  return (
    <div className="space-y-6">
      {/* Header card */}
      <div className="p-5 rounded-xl border border-border/40 bg-card/60 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
        <div className="flex items-center gap-4">
          <div className="p-3 rounded-xl bg-primary/10 text-primary">
            <ShieldCheck className="w-8 h-8" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h3 className="text-base font-semibold text-foreground">Architecture Audit (Module 01)</h3>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-500/10 text-emerald-500">
                {readiness?.readinessStatus ?? 'READY'}
              </span>
            </div>
            <p className="text-xs text-muted-foreground mt-0.5">Automated architectural compliance matrix and tenant isolation verification</p>
          </div>
        </div>

        <button
          onClick={onRunAudit}
          disabled={auditing}
          className="px-3.5 py-2 text-xs font-medium rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 transition inline-flex items-center gap-1.5 disabled:opacity-50"
        >
          {auditing ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
          Run Audit Sweep
        </button>
      </div>

      {/* Findings table */}
      <div className="rounded-xl border border-border/40 bg-card/60 p-5 space-y-3">
        <h4 className="text-sm font-semibold text-foreground">Audit Verification Findings</h4>
        <div className="overflow-x-auto rounded-lg border border-border/30">
          <table className="w-full text-left text-xs">
            <thead className="bg-muted/40 border-b border-border/30 text-muted-foreground uppercase text-[10px] font-semibold">
              <tr>
                <th className="py-2.5 px-3">Severity</th>
                <th className="py-2.5 px-3">Category</th>
                <th className="py-2.5 px-3">Title / Finding</th>
                <th className="py-2.5 px-3">Recommendation</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border/20">
              {loading ? (
                <tr><td colSpan={4} className="py-6 text-center text-muted-foreground animate-pulse">Running audit evaluation...</td></tr>
              ) : findings.length === 0 ? (
                <tr>
                  <td colSpan={4} className="py-6 text-center text-muted-foreground">
                    <span className="inline-flex items-center gap-1.5 text-emerald-500 font-medium">
                      <CheckCircle2 className="w-4 h-4" />
                      Zero architectural findings. All compliance standards satisfied.
                    </span>
                  </td>
                </tr>
              ) : (
                findings.map(f => (
                  <tr key={f.id} className="hover:bg-muted/20 transition">
                    <td className="py-2.5 px-3">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                        f.severity === 'CRITICAL' ? 'bg-destructive/10 text-destructive' : 'bg-amber-500/10 text-amber-500'
                      }`}>
                        {f.severity}
                      </span>
                    </td>
                    <td className="py-2.5 px-3 text-muted-foreground">{f.category}</td>
                    <td className="py-2.5 px-3 font-semibold text-foreground">{f.title}</td>
                    <td className="py-2.5 px-3 text-muted-foreground">{f.recommendation}</td>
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

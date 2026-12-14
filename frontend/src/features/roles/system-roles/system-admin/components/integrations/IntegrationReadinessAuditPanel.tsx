import React from 'react';
import { ReadinessOverview, IntegrationFinding, RoleCapabilityMatrixItem } from '../../types/system-admin-integrations.types';
import { ShieldCheck, AlertCircle, Play, RefreshCw, CheckCircle2 } from 'lucide-react';

interface Props {
  readiness: ReadinessOverview | null;
  findings: IntegrationFinding[];
  matrix?: RoleCapabilityMatrixItem[];
  onRunAudit: () => Promise<unknown>;
  auditing: boolean;
  loading: boolean;
}

export const IntegrationReadinessAuditPanel: React.FC<Props> = ({
  readiness,
  findings,
  matrix = [],
  onRunAudit,
  auditing,
  loading,
}) => {
  return (
    <div className="space-y-6">
      {/* Header card */}
      <div className="p-5 rounded-xl border border-slate-200 bg-white flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
        <div className="flex items-center gap-4">
          <div className="p-3 rounded-xl bg-blue-50 text-blue-600">
            <ShieldCheck className="w-8 h-8" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h3 className="text-base font-semibold text-slate-900">Architecture Audit (Module 01)</h3>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-500/10 text-emerald-500">
                {readiness?.readinessStatus ?? 'READY'}
              </span>
            </div>
            <p className="text-xs text-slate-500 mt-0.5">Automated architectural compliance matrix and tenant isolation verification</p>
          </div>
        </div>

        <button
          onClick={onRunAudit}
          disabled={auditing}
          className="px-3.5 py-2 text-xs font-medium rounded-lg bg-blue-600 text-white hover:bg-blue-700 transition inline-flex items-center gap-1.5 disabled:opacity-50"
        >
          {auditing ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
          Run Audit Sweep
        </button>
      </div>

      {/* Findings table */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
        <h4 className="text-sm font-semibold text-slate-900">Audit Verification Findings</h4>
        <div className="overflow-x-auto rounded-lg border border-slate-100">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-100/40 border-b border-slate-100 text-slate-500 uppercase text-[10px] font-semibold">
              <tr>
                <th className="py-2.5 px-3">Severity</th>
                <th className="py-2.5 px-3">Category</th>
                <th className="py-2.5 px-3">Title / Finding</th>
                <th className="py-2.5 px-3">Recommendation</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border/20">
              {loading ? (
                <tr><td colSpan={4} className="py-6 text-center text-slate-500 animate-pulse">Running audit evaluation...</td></tr>
              ) : findings.length === 0 ? (
                <tr>
                  <td colSpan={4} className="py-6 text-center text-slate-500">
                    <span className="inline-flex items-center gap-1.5 text-emerald-500 font-medium">
                      <CheckCircle2 className="w-4 h-4" />
                      Zero architectural findings. All compliance standards satisfied.
                    </span>
                  </td>
                </tr>
              ) : (
                findings.map(f => (
                  <tr key={f.id} className="hover:bg-slate-50/20 transition">
                    <td className="py-2.5 px-3">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                        f.severity === 'CRITICAL' ? 'bg-destructive/10 text-destructive' : 'bg-amber-500/10 text-amber-500'
                      }`}>
                        {f.severity}
                      </span>
                    </td>
                    <td className="py-2.5 px-3 text-slate-500">{f.category}</td>
                    <td className="py-2.5 px-3 font-semibold text-slate-900">{f.title}</td>
                    <td className="py-2.5 px-3 text-slate-500">{f.recommendation}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Role Capability Matrix */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
        <h4 className="text-sm font-semibold text-slate-900">Role Integration Capability Matrix ({matrix.length})</h4>
        <div className="overflow-x-auto rounded-lg border border-slate-100">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-100/40 border-b border-slate-100 text-slate-500 uppercase text-[10px] font-semibold">
              <tr>
                <th className="py-2.5 px-3">Role</th>
                <th className="py-2.5 px-3">Capability</th>
                <th className="py-2.5 px-3">Scope</th>
                <th className="py-2.5 px-3">Permitted</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border/20">
              {matrix.length === 0 ? (
                <tr><td colSpan={4} className="py-5 text-center text-slate-500">No capability matrix entries returned.</td></tr>
              ) : (
                matrix.map((m, idx) => (
                  <tr key={`${m.role}-${m.capability}-${idx}`}>
                    <td className="py-2 px-3 font-semibold text-slate-900">{m.role}</td>
                    <td className="py-2 px-3 font-mono text-[11px] text-slate-600">{m.capability}</td>
                    <td className="py-2 px-3 text-slate-500">{m.scope}</td>
                    <td className="py-2 px-3">{m.permitted ? 'ALLOWED' : 'DENIED'}</td>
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

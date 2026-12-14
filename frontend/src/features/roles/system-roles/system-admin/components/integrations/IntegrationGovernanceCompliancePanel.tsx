import React from 'react';
import { GovernanceSummary, GovernanceAuditLog } from '../../types/system-admin-integrations.types';
import { ShieldCheck, Lock, CheckCircle2, ShieldAlert, Play, RefreshCw } from 'lucide-react';

interface Props {
  summary: GovernanceSummary | null;
  auditLogs: GovernanceAuditLog[];
  onApplyLegalHold: (id: number) => Promise<unknown>;
  onVerifyIntegrity: () => Promise<unknown>;
  verifying: boolean;
  loading: boolean;
}

export const IntegrationGovernanceCompliancePanel: React.FC<Props> = ({
  summary,
  auditLogs,
  onApplyLegalHold,
  onVerifyIntegrity,
  verifying,
  loading,
}) => {
  return (
    <div className="space-y-6">
      {/* Metrics Header */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="p-4 rounded-xl border border-slate-200 bg-white">
          <div className="flex items-center justify-between text-xs text-slate-500">
            <span>Compliance Posture</span>
            <ShieldCheck className="w-4 h-4 text-emerald-500" />
          </div>
          <div className="text-2xl font-bold font-space-grotesk mt-2 text-slate-900">
            {summary ? `${summary.complianceScorePercentage}%` : '—'}
          </div>
          <p className="text-xs text-slate-500 mt-1">SOC-2 & ISO 27001 aligned</p>
        </div>

        <div className="p-4 rounded-xl border border-slate-200 bg-white">
          <div className="flex items-center justify-between text-xs text-slate-500">
            <span>Immutable Audit Logs</span>
            <Lock className="w-4 h-4 text-blue-600" />
          </div>
          <div className="text-2xl font-bold font-space-grotesk mt-2 text-slate-900">
            {(summary?.totalAuditLogs ?? 0).toLocaleString()}
          </div>
          <p className="text-xs text-slate-500 mt-1">{summary?.activeLegalHoldsCount ?? 0} active legal holds</p>
        </div>

        <div className="p-4 rounded-xl border border-slate-200 bg-white flex flex-col justify-between">
          <div className="flex items-center justify-between text-xs text-slate-500">
            <span>Cryptographic Chain</span>
            <CheckCircle2 className="w-4 h-4 text-emerald-500" />
          </div>
          <div className="flex items-center justify-between mt-2">
            <span className={`text-xs font-semibold ${summary?.integrityVerified ? 'text-emerald-600' : 'text-amber-600'}`}>
              {summary ? (summary.integrityVerified ? 'SHA-256 Validated' : 'Verification Required') : '—'}
            </span>
            <button
              onClick={onVerifyIntegrity}
              disabled={verifying}
              className="px-2.5 py-1 text-xs rounded-lg bg-blue-600 text-white hover:bg-blue-700 transition inline-flex items-center gap-1 disabled:opacity-50"
            >
              {verifying ? <RefreshCw className="w-3 h-3 animate-spin" /> : <Play className="w-3 h-3" />}
              Verify Now
            </button>
          </div>
        </div>
      </div>

      {/* Governance Audit Log Table */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
        <h4 className="text-sm font-semibold text-slate-900">Audit Log Immutability & Legal Holds</h4>
        <div className="overflow-x-auto rounded-lg border border-slate-100">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-100/40 border-b border-slate-100 text-slate-500 uppercase text-[10px] font-semibold">
              <tr>
                <th className="py-2 px-3">Actor / Principal</th>
                <th className="py-2 px-3">Action</th>
                <th className="py-2 px-3">Target Resource</th>
                <th className="py-2 px-3">Cryptographic Hash</th>
                <th className="py-2 px-3">Legal Hold</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border/20">
              {loading ? (
                <tr><td colSpan={5} className="py-6 text-center text-slate-500 animate-pulse">Loading audit chain...</td></tr>
              ) : auditLogs.length === 0 ? (
                <tr><td colSpan={5} className="py-6 text-center text-slate-500">No governance audit logs recorded.</td></tr>
              ) : (
                auditLogs.map(l => (
                  <tr key={l.id} className="hover:bg-slate-50/20 transition">
                    <td className="py-2.5 px-3 font-semibold text-slate-900">{l.actor}</td>
                    <td className="py-2.5 px-3 font-mono text-[11px] text-slate-500">{l.action}</td>
                    <td className="py-2.5 px-3 text-slate-500">{l.targetResource}</td>
                    <td className="py-2.5 px-3 font-mono text-[10px] text-slate-500 truncate max-w-[140px]">{l.hash || '—'}</td>
                    <td className="py-2.5 px-3">
                      {l.legalHold ? (
                        <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-amber-500/10 text-amber-500">ON HOLD</span>
                      ) : (
                        <button
                          onClick={() => onApplyLegalHold(l.id)}
                          className="px-2 py-0.5 rounded text-[10px] bg-secondary hover:bg-secondary/80 text-slate-900 border border-slate-100"
                        >
                          Apply Hold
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

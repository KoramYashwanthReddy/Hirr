import React, { useState } from 'react';
import { SecurityFinding } from '../../../types/system-admin-security.types';
import { ShieldCheck, Filter, CheckCircle2 } from 'lucide-react';

interface Props {
  findings: SecurityFinding[];
  loading: boolean;
  severityFilter: string;
  onSeverityChange: (sev: string) => void;
  statusFilter: string;
  onStatusChange: (st: string) => void;
  onVerify: (id: string, notes?: string) => Promise<void>;
  onRefresh: () => void;
}

export const SecurityFindingsTable: React.FC<Props> = ({
  findings,
  loading,
  severityFilter,
  onSeverityChange,
  statusFilter,
  onStatusChange,
  onVerify,
}) => {
  const [verifyingId, setVerifyingId] = useState<string | null>(null);

  const handleVerify = async (id: string) => {
    setVerifyingId(id);
    try {
      await onVerify(id, 'Verified via Security Posture Console');
    } finally {
      setVerifyingId(null);
    }
  };

  const getSeverityBadge = (sev: string) => {
    switch (sev) {
      case 'CRITICAL': return 'bg-rose-50 text-rose-700 border-rose-200';
      case 'HIGH': return 'bg-amber-50 text-amber-700 border-amber-200';
      case 'MEDIUM': return 'bg-yellow-50 text-yellow-700 border-yellow-200';
      default: return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  };

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      <div className="p-5 border-b border-slate-100 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold text-slate-900 flex items-center gap-2">
            <ShieldCheck className="w-4 h-4 text-emerald-600" />
            Security &amp; Compliance Findings
          </h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Static, dynamic, and runtime vulnerability audit findings across all platform components
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Filter className="w-3.5 h-3.5 text-slate-400" />
          <select
            value={severityFilter}
            onChange={(e) => onSeverityChange(e.target.value)}
            className="text-xs rounded-xl border border-slate-200 px-2.5 py-1.5 bg-slate-50 text-slate-700"
          >
            <option value="">All Severities</option>
            <option value="CRITICAL">Critical</option>
            <option value="HIGH">High</option>
            <option value="MEDIUM">Medium</option>
          </select>
          <select
            value={statusFilter}
            onChange={(e) => onStatusChange(e.target.value)}
            className="text-xs rounded-xl border border-slate-200 px-2.5 py-1.5 bg-slate-50 text-slate-700"
          >
            <option value="">All Statuses</option>
            <option value="CONFIRMED">Confirmed</option>
            <option value="REMEDIATED">Remediated</option>
            <option value="VERIFIED">Verified</option>
          </select>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50/75 border-b border-slate-200 text-[11px] font-bold text-slate-600 uppercase tracking-wider">
              <th className="py-3 px-4">Finding / CWE</th>
              <th className="py-3 px-4">Component</th>
              <th className="py-3 px-4">Severity</th>
              <th className="py-3 px-4">Status</th>
              <th className="py-3 px-4">Detected</th>
              <th className="py-3 px-4 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 text-xs">
            {loading ? (
              <tr><td colSpan={6} className="py-8 text-center text-slate-400">Loading security findings...</td></tr>
            ) : findings.length === 0 ? (
              <tr><td colSpan={6} className="py-8 text-center text-slate-400">No security findings matching criteria.</td></tr>
            ) : (
              findings.map((f) => (
                <tr key={f.findingId} className="hover:bg-slate-50/50 transition-colors">
                  <td className="py-3.5 px-4">
                    <div className="font-semibold text-slate-900">{f.title}</div>
                    <div className="text-[11px] font-mono text-slate-400">{f.findingId} • {f.cweCode}</div>
                  </td>
                  <td className="py-3.5 px-4 font-mono text-slate-600 text-[11px]">{f.affectedComponent}</td>
                  <td className="py-3.5 px-4">
                    <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${getSeverityBadge(f.severity)}`}>
                      {f.severity}
                    </span>
                  </td>
                  <td className="py-3.5 px-4">
                    <span className="font-semibold text-slate-700 text-[11px]">{f.status}</span>
                  </td>
                  <td className="py-3.5 px-4 text-slate-500 text-[11px]">
                    {new Date(f.detectedAt).toLocaleDateString()}
                  </td>
                  <td className="py-3.5 px-4 text-right">
                    {f.status !== 'VERIFIED' && (
                      <button
                        type="button"
                        onClick={() => handleVerify(f.findingId)}
                        disabled={verifyingId === f.findingId}
                        className="px-2.5 py-1 text-[11px] font-semibold rounded-lg bg-emerald-50 text-emerald-700 hover:bg-emerald-100 border border-emerald-200 transition-colors inline-flex items-center gap-1 cursor-pointer"
                      >
                        <CheckCircle2 className="w-3 h-3" />
                        {verifyingId === f.findingId ? 'Verifying...' : 'Verify'}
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
  );
};

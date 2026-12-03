import React from 'react';
import { ScrollText, Search, ShieldCheck, ShieldAlert } from 'lucide-react';
import { FeatureAuditItem } from '../../../types/system-admin-features.types';

interface Props {
  auditLogs: FeatureAuditItem[];
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
  category: string;
  onCategoryChange: (v: string) => void;
  outcome: string;
  onOutcomeChange: (v: string) => void;
}

export const FeatureAuditTable: React.FC<Props> = ({
  auditLogs,
  loading,
  search,
  onSearchChange,
  category,
  onCategoryChange,
  outcome,
  onOutcomeChange,
}) => {
  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      <div className="p-5 border-b border-slate-100 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="flex flex-1 items-center gap-3">
          <div className="relative flex-1 max-w-sm">
            <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => onSearchChange(e.target.value)}
              placeholder="Search by action, actor email, flag..."
              className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50 focus:bg-white focus:outline-none"
            />
          </div>
          <select
            value={outcome}
            onChange={(e) => onOutcomeChange(e.target.value)}
            className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700 focus:outline-none"
          >
            <option value="ALL">All Outcomes</option>
            <option value="SUCCESS">Success</option>
            <option value="FAILURE">Failure</option>
            <option value="DENIED">Denied</option>
          </select>
        </div>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading cryptographically verified audit records...</span>
        </div>
      ) : auditLogs.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <ScrollText className="w-10 h-10 text-slate-300 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No audit log records found.</p>
          <p className="text-slate-400 mt-1">All mutations and toggle state changes are recorded with SHA-256 integrity hashes.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-4">Timestamp</th>
                <th className="py-3 px-4">Action &amp; Target</th>
                <th className="py-3 px-4">Actor</th>
                <th className="py-3 px-4">Summary</th>
                <th className="py-3 px-4">Outcome</th>
                <th className="py-3 px-4 font-mono text-right">Correlation ID</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {auditLogs.map((log) => (
                <tr key={log.id} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-3.5 px-4 text-slate-500 font-mono text-[11px] whitespace-nowrap">
                    {log.timestamp ? new Date(log.timestamp).toLocaleString() : '—'}
                  </td>
                  <td className="py-3.5 px-4">
                    <span className="font-bold text-slate-900">{log.action}</span>
                    {log.featureKey && <div className="font-mono text-blue-600 text-[11px] mt-0.5">{log.featureKey}</div>}
                  </td>
                  <td className="py-3.5 px-4">
                    <div className="font-medium text-slate-800">{log.actorEmail || 'System Superadmin'}</div>
                    {log.actorRole && <div className="text-[10px] text-slate-400 font-mono">{log.actorRole}</div>}
                  </td>
                  <td className="py-3.5 px-4 text-slate-600 max-w-xs truncate">{log.changeSummary || '—'}</td>
                  <td className="py-3.5 px-4">
                    <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[10px] font-bold border ${
                      log.outcome === 'SUCCESS'
                        ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                        : 'bg-rose-50 text-rose-700 border-rose-200'
                    }`}>
                      {log.outcome === 'SUCCESS' ? <ShieldCheck className="w-3 h-3" /> : <ShieldAlert className="w-3 h-3" />}
                      {log.outcome}
                    </span>
                  </td>
                  <td className="py-3.5 px-4 text-right font-mono text-[11px] text-slate-400 max-w-[120px] truncate" title={log.correlationId}>
                    {log.correlationId || '—'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

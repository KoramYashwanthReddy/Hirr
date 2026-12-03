import React from 'react';
import { ScrollText, Search, ShieldAlert } from 'lucide-react';
import { EmergencyAuditItem } from '../../../types/system-admin-automations.types';

interface Props {
  auditLogs: EmergencyAuditItem[];
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
}

export const AutomationEmergencyAuditTable: React.FC<Props> = ({
  auditLogs,
  loading,
  search,
  onSearchChange,
}) => {
  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      <div className="p-5 border-b border-slate-100 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h3 className="font-bold text-sm text-slate-900">Emergency Control Audit Trail</h3>
          <p className="text-xs text-slate-500 mt-0.5">Immutable record of kill switch interventions, action toggles, and operator justifications</p>
        </div>

        <div className="relative w-full max-w-sm">
          <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={search}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder="Search audit trail by reason, actor..."
            className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50 focus:bg-white focus:outline-none"
          />
        </div>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading emergency audit logs...</span>
        </div>
      ) : auditLogs.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <ScrollText className="w-10 h-10 text-slate-300 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No emergency interventions recorded.</p>
          <p className="text-slate-400 mt-1">Audit log will record all kill-switch toggles with mandatory operator justifications.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-4">Timestamp</th>
                <th className="py-3 px-4">Control Type</th>
                <th className="py-3 px-4">Target</th>
                <th className="py-3 px-4">Transition</th>
                <th className="py-3 px-4">Reason &amp; Justification</th>
                <th className="py-3 px-4 text-right">Operator</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {auditLogs.map((log) => (
                <tr key={log.id} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-3.5 px-4 font-mono text-slate-600">{new Date(log.timestamp).toLocaleString()}</td>
                  <td className="py-3.5 px-4 font-mono font-bold text-slate-900">{log.controlType}</td>
                  <td className="py-3.5 px-4 font-mono text-slate-700">{log.actionTarget || 'GLOBAL'}</td>
                  <td className="py-3.5 px-4">
                    <span className="text-slate-500">{log.previousState}</span>
                    <span className="mx-1 text-slate-400">→</span>
                    <span className="font-bold text-slate-900">{log.newState}</span>
                  </td>
                  <td className="py-3.5 px-4 text-slate-800 font-medium max-w-sm truncate">{log.reason}</td>
                  <td className="py-3.5 px-4 text-right font-mono text-slate-600">{log.updatedBy}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

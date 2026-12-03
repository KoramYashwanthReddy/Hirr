import React from 'react';
import { AlertTriangle, ShieldCheck, CheckCircle2 } from 'lucide-react';
import { AutomationInvestigationItem } from '../../../types/system-admin-automations.types';

export const AutomationInvestigationsTable: React.FC<{
  investigations: AutomationInvestigationItem[];
  loading: boolean;
}> = ({ investigations, loading }) => {
  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      <div className="p-5 border-b border-slate-100 flex items-center justify-between">
        <div>
          <h3 className="font-bold text-sm text-slate-900">Failure Investigations &amp; DLQ Triage</h3>
          <p className="text-xs text-slate-500 mt-0.5">Incident cases opened for persistent automation execution failures and dead-letter exceptions</p>
        </div>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading incident triage...</span>
        </div>
      ) : investigations.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <ShieldCheck className="w-10 h-10 text-emerald-400 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No active failure investigations.</p>
          <p className="text-slate-400 mt-1">Dead-letter queue healthy. Zero unhandled automation exceptions on record.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-4">Incident Ref</th>
                <th className="py-3 px-4">Source Module</th>
                <th className="py-3 px-4">Failure Category</th>
                <th className="py-3 px-4">Severity</th>
                <th className="py-3 px-4">Assigned To</th>
                <th className="py-3 px-4 text-center">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {investigations.map((inv) => (
                <tr key={inv.id} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-3.5 px-4 font-mono font-bold text-slate-900">{inv.incidentRef}</td>
                  <td className="py-3.5 px-4 font-mono text-slate-600">{inv.sourceModule}</td>
                  <td className="py-3.5 px-4 text-slate-800 font-semibold">{inv.failureCategory}</td>
                  <td className="py-3.5 px-4">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-amber-50 text-amber-700 border border-amber-200">
                      {inv.severity}
                    </span>
                  </td>
                  <td className="py-3.5 px-4 text-slate-600">{inv.assignedTo || 'Unassigned'}</td>
                  <td className="py-3.5 px-4 text-center">
                    <span className="px-2.5 py-1 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700">
                      {inv.status}
                    </span>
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

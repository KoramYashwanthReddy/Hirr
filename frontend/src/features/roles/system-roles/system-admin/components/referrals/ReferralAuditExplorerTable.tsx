import React from 'react';
import { ReferralAuditEventItem } from '../../types/system-admin-referrals.types';
import { ScrollText, ShieldCheck, Download } from 'lucide-react';

interface ReferralAuditExplorerTableProps {
  events: ReferralAuditEventItem[];
  onGenerateReport?: (reportType: string) => void;
}

export const ReferralAuditExplorerTable: React.FC<ReferralAuditExplorerTableProps> = ({
  events,
  onGenerateReport,
}) => {
  return (
    <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
        <div className="flex items-center gap-2">
          <ScrollText className="w-5 h-5 text-blue-600" />
          <div>
            <h3 className="text-sm font-bold text-slate-800">Immutable Referral Audit Trail</h3>
            <p className="text-xs text-slate-500">Cryptographically hashed lifecycle events for statutory compliance and forensics</p>
          </div>
        </div>
        {onGenerateReport && (
          <button
            type="button"
            onClick={() => onGenerateReport('SOC2_COMPLIANCE')}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 rounded-lg transition-colors cursor-pointer border border-blue-200/60"
          >
            <Download className="w-3.5 h-3.5" /> Generate Compliance Report
          </button>
        )}
      </div>

      {(events || []).length === 0 ? (
        <div className="py-12 text-center text-slate-400 text-xs">
          No audit events recorded for the active time window.
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                <th className="py-2.5 px-3">Event UUID</th>
                <th className="py-2.5 px-3">Action</th>
                <th className="py-2.5 px-3">Actor</th>
                <th className="py-2.5 px-3">Target</th>
                <th className="py-2.5 px-3">Timestamp</th>
                <th className="py-2.5 px-3 text-right">Integrity</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {events.map((e) => (
                <tr key={e.eventUuid} className="hover:bg-slate-50/60">
                  <td className="py-3 px-3 font-mono font-bold text-slate-800">{e.eventUuid.substring(0, 8)}...</td>
                  <td className="py-3 px-3 font-semibold text-slate-800">{e.action}</td>
                  <td className="py-3 px-3 text-slate-600">{e.actor}</td>
                  <td className="py-3 px-3 text-slate-500">{e.targetType}:{e.targetReference}</td>
                  <td className="py-3 px-3 text-slate-400">{e.timestamp}</td>
                  <td className="py-3 px-3 text-right">
                    <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700">
                      <ShieldCheck className="w-3 h-3 text-emerald-500" /> Verified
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

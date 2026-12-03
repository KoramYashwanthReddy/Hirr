import React from 'react';
import {
  FileText,
  ShieldCheck,
  CheckCircle2,
  Clock,
  Terminal,
} from 'lucide-react';
import { AdminActivityLogItem } from '../../../types/system-admin-profile.types';

export interface AdminProfileAuditTabProps {
  activityLogs: AdminActivityLogItem[];
}

export const AdminProfileAuditTab: React.FC<AdminProfileAuditTabProps> = ({
  activityLogs,
}) => {
  return (
    <div className="space-y-6">
      <div className="rounded-2xl border border-slate-200/90 bg-white p-6 shadow-xs">
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-xl bg-blue-50 text-blue-600 border border-blue-200">
              <FileText className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-base font-bold font-display text-slate-900">
                Administrator Audit Trail
              </h2>
              <p className="text-xs text-slate-500">
                Cryptographically verifiable, immutable SHA-256 event trail logged for this Super Admin.
              </p>
            </div>
          </div>
          <span className="hidden sm:inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-mono font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
            <ShieldCheck className="w-3.5 h-3.5 text-emerald-600" />
            SHA-256 Sealed
          </span>
        </div>

        {activityLogs.length === 0 ? (
          <div className="text-center py-12 text-slate-400 text-xs">
            No recent administrative activity recorded.
          </div>
        ) : (
          <div className="divide-y divide-slate-100">
            {activityLogs.map((log) => (
              <div key={log.id} className="py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-2 hover:bg-slate-50/60 px-2 rounded-xl transition-colors">
                <div className="flex items-start gap-3">
                  <div className="p-1.5 rounded-lg bg-slate-100 text-slate-600 mt-0.5 shrink-0">
                    <Terminal className="w-3.5 h-3.5" />
                  </div>
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      <span className="text-xs font-bold text-slate-900 font-mono">{log.action}</span>
                      <span className="text-[9px] font-mono font-bold uppercase tracking-wider text-slate-500 bg-slate-100 px-1.5 py-0.2 rounded">
                        {log.category}
                      </span>
                    </div>
                    <p className="text-xs text-slate-500 mt-0.5">{log.details}</p>
                    <div className="text-[10px] font-mono text-slate-400 mt-0.5">
                      Trace: {log.correlationId} • IP: {log.ipAddress}
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-2 shrink-0 self-start sm:self-center pl-8 sm:pl-0">
                  <span className="inline-flex items-center gap-1 text-[10px] font-mono font-bold text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded border border-emerald-200">
                    <CheckCircle2 className="w-3 h-3 text-emerald-600" />
                    {log.status}
                  </span>
                  <span className="text-[10px] font-mono text-slate-400 flex items-center gap-1">
                    <Clock className="w-3 h-3" />
                    {log.timestamp}
                  </span>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};

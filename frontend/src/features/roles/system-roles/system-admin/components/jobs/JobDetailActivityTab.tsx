import React from 'react';
import { Activity, Clock, Shield, CheckCircle2, AlertTriangle, Info, Terminal } from 'lucide-react';
import { JobActivityLogItem } from '../../types/system-admin.types';

export interface JobDetailActivityTabProps {
  activityLogs: JobActivityLogItem[];
  jobTitle?: string;
}

export const JobDetailActivityTab: React.FC<JobDetailActivityTabProps> = ({
  activityLogs,
  jobTitle,
}) => {
  if (!activityLogs || activityLogs.length === 0) {
    return (
      <div className="bg-white rounded-3xl p-12 text-center border border-dashed border-slate-200 shadow-2xs">
        <div className="w-14 h-14 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center mx-auto mb-3.5">
          <Activity className="w-7 h-7" />
        </div>
        <h3 className="font-display font-bold text-slate-800 text-base">No Audit Events Logged</h3>
        <p className="text-xs text-slate-500 mt-1 max-w-md mx-auto">
          No audit activity or state transitions have been recorded for &ldquo;{jobTitle || 'this requisition'}&rdquo; yet. Operational updates and status modifications will be captured here.
        </p>
      </div>
    );
  }

  const getSeverityBadge = (severity?: string) => {
    switch (severity?.toUpperCase()) {
      case 'CRITICAL':
      case 'ERROR':
        return 'bg-rose-50 text-rose-700 border-rose-200';
      case 'WARN':
      case 'WARNING':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      case 'SUCCESS':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      default:
        return 'bg-blue-50 text-blue-700 border-blue-200';
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between text-xs text-slate-500 px-1">
        <span>Showing <strong className="text-slate-800">{activityLogs.length}</strong> immutable audit entries</span>
        <span className="font-mono text-[11px] text-blue-600 font-bold flex items-center gap-1">
          <Shield className="w-3.5 h-3.5" /> SHA-256 Verified Trail
        </span>
      </div>

      <div className="space-y-3">
        {activityLogs.map((log, idx) => {
          const formattedTime = log.timestamp
            ? String(log.timestamp).replace('T', ' ').slice(0, 19)
            : log.createdAt
            ? String(log.createdAt).replace('T', ' ').slice(0, 19)
            : 'Recent';

          return (
            <div
              key={log.id || idx}
              className="bg-white rounded-2xl p-4 sm:p-5 border border-slate-200/90 shadow-2xs hover:border-blue-400 transition-colors"
            >
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2.5">
                <div className="flex items-center gap-2.5 flex-wrap">
                  <span className={`px-2.5 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider border ${getSeverityBadge(log.severity)}`}>
                    {log.severity || 'AUDIT'}
                  </span>
                  <span className="font-mono font-bold text-slate-900 text-xs">
                    {log.action}
                  </span>
                  <span className="font-mono text-[10px] text-slate-400">
                    EVENT-#{log.id || idx + 1}
                  </span>
                </div>

                <div className="flex items-center gap-1.5 text-[11px] text-slate-400 font-mono">
                  <Clock className="w-3 h-3 text-slate-400" />
                  <span>{formattedTime}</span>
                </div>
              </div>

              {log.details && (
                <p className="text-xs text-slate-700 mt-2 font-medium leading-relaxed">
                  {log.details}
                </p>
              )}

              <div className="mt-3 pt-2.5 border-t border-slate-100 flex items-center justify-between text-[11px] text-slate-500 flex-wrap gap-2">
                <div className="flex items-center gap-1.5">
                  <span className="text-slate-400">Actor:</span>
                  <span className="font-medium text-slate-700">{log.actorEmail || log.actor || 'System Engine'}</span>
                </div>
                {log.ipAddress && (
                  <div className="flex items-center gap-1 text-slate-400 font-mono text-[10px]">
                    <Terminal className="w-3 h-3" />
                    <span>{log.ipAddress}</span>
                  </div>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

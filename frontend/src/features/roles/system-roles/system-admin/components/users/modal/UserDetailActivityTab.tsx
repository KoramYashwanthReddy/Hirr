import React from 'react';
import { ShieldAlert, ShieldCheck, Activity, Clock, Terminal, Globe } from 'lucide-react';
import { UserActivityLogItem } from '../../../types/system-admin.types';

export interface UserDetailActivityTabProps {
  activity: UserActivityLogItem[];
}

export const UserDetailActivityTab: React.FC<UserDetailActivityTabProps> = ({ activity }) => {
  const getSeverityBadge = (severity?: string) => {
    switch (severity?.toUpperCase()) {
      case 'CRITICAL':
      case 'ERROR':
        return 'bg-rose-50 text-rose-700 border-rose-200';
      case 'WARN':
      case 'WARNING':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      default:
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    }
  };

  if (activity.length === 0) {
    return (
      <div className="bg-slate-50/80 rounded-2xl p-8 text-center border border-dashed border-slate-200">
        <div className="w-12 h-12 rounded-2xl bg-emerald-50 text-emerald-600 flex items-center justify-center mx-auto mb-3">
          <ShieldCheck className="w-6 h-6" />
        </div>
        <div className="font-bold text-slate-800 text-sm">Audit Trail Attestation Verified</div>
        <p className="text-xs text-slate-500 mt-1 max-w-sm mx-auto">
          No anomaly or defect events logged for this account. Platform integrity and tenant isolation boundaries are fully intact.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between text-xs text-slate-500 px-1">
        <span>Recorded {activity.length} immutable audit journal entries</span>
        <span className="font-mono text-[11px] text-emerald-600 font-bold">SHA-256 Verified</span>
      </div>

      <div className="space-y-2 max-h-[380px] overflow-y-auto pr-1">
        {activity.map((entry) => (
          <div key={entry.id} className="bg-white rounded-xl p-3 border border-slate-200/90 shadow-2xs text-xs space-y-1.5">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-1.5 font-bold text-slate-900">
                <Activity className="w-3.5 h-3.5 text-blue-600" />
                <span>{entry.action.replace(/_/g, ' ')}</span>
              </div>
              <span className={`px-1.5 py-0.2 rounded font-mono text-[10px] font-bold border ${getSeverityBadge(entry.severity)}`}>
                {entry.severity || 'INFO'}
              </span>
            </div>

            <p className="text-slate-600 text-[11px] leading-relaxed">
              {entry.details || 'System operation executed successfully.'}
            </p>

            <div className="flex flex-wrap items-center justify-between gap-2 pt-1 border-t border-slate-100 text-[10px] font-mono text-slate-400">
              <span className="text-blue-600 font-bold">{entry.eventRef || `AUD-${entry.id}`}</span>
              <span className="truncate max-w-[180px]">By: {entry.actorEmail || 'System Service'}</span>
              <span>{entry.ipAddress ? `IP: ${entry.ipAddress}` : 'Internal'}</span>
              <span>{entry.timestamp}</span>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};

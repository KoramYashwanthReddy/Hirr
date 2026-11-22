import React from 'react';
import { Activity, Shield, Terminal, Clock } from 'lucide-react';
import { CompanyActivityItem } from '../../../types/system-admin.types';

export interface CompanyDetailActivityTabProps {
  activity: CompanyActivityItem[];
}

export const CompanyDetailActivityTab: React.FC<CompanyDetailActivityTabProps> = ({ activity }) => {
  if (activity.length === 0) {
    return (
      <div className="py-12 text-center text-xs text-slate-400 bg-slate-50/50 rounded-2xl border border-dashed border-slate-200">
        <Activity className="w-8 h-8 mx-auto mb-2 text-slate-300" />
        <p className="font-semibold text-slate-600">No activity recorded</p>
        <p className="text-[11px] text-slate-400 mt-0.5">Audit log records for this company will be tracked automatically.</p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between text-xs text-slate-500 font-semibold px-1">
        <span>Company Audit Trail ({activity.length} events)</span>
        <span className="font-mono text-[11px]">SHA-256 Tamper-Evident</span>
      </div>

      <div className="space-y-2">
        {activity.map((item, index) => (
          <div
            key={item.id ?? index}
            className="p-3 rounded-xl border border-slate-100 bg-slate-50/50 hover:bg-white transition-all text-xs flex items-start justify-between gap-3"
          >
            <div className="space-y-1 min-w-0">
              <div className="flex items-center gap-2">
                <span className="w-2 h-2 rounded-full bg-blue-600 shrink-0" />
                <span className="font-bold text-slate-800 truncate">{item.title}</span>
                {item.category && (
                  <span className="px-1.5 py-0.2 rounded text-[10px] font-mono font-bold bg-slate-200 text-slate-700">
                    {item.category}
                  </span>
                )}
              </div>
              <div className="text-[11px] text-slate-500 font-mono flex flex-wrap items-center gap-2.5">
                {item.actor && <span>Actor: <strong className="text-slate-700">{item.actor}</strong></span>}
                {item.ipAddress && <span>IP: {item.ipAddress}</span>}
                {item.logId && <span>Ref: #{item.logId}</span>}
              </div>
            </div>

            <div className="text-[11px] font-mono text-slate-400 shrink-0 flex items-center gap-1">
              <Clock className="w-3 h-3" />
              <span>{item.timestamp}</span>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};

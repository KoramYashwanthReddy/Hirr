import React from 'react';
import { History, Clock, ArrowRight, Shield } from 'lucide-react';
import { VerificationEventItem } from '../../../types/system-admin.types';

export interface VerificationEventsTabProps {
  events: VerificationEventItem[];
}

export const VerificationEventsTab: React.FC<VerificationEventsTabProps> = ({ events }) => {
  if (events.length === 0) {
    return (
      <div className="py-12 text-center text-xs text-slate-400 bg-slate-50/50 rounded-2xl border border-dashed border-slate-200">
        <History className="w-8 h-8 mx-auto mb-2 text-slate-300" />
        <p className="font-semibold text-slate-600">No verification events logged yet</p>
        <p className="text-[11px] text-slate-400 mt-0.5">Workflow transitions and decision logs will appear here.</p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between text-xs text-slate-500 font-semibold px-1">
        <span>Verification Audit Log ({events.length} events)</span>
        <span className="font-mono text-[11px]">SHA-256 Tamper-Evident</span>
      </div>

      <div className="space-y-2.5">
        {events.map((ev, index) => (
          <div
            key={ev.id ?? index}
            className="p-3.5 rounded-2xl border border-slate-200/90 bg-white shadow-2xs text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-3"
          >
            <div className="space-y-1 min-w-0">
              <div className="flex items-center gap-2">
                <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-slate-100 text-slate-700">
                  {ev.fromStatus || 'INITIAL'}
                </span>
                <ArrowRight className="w-3 h-3 text-slate-400 shrink-0" />
                <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-blue-50 text-blue-700 border border-blue-200">
                  {ev.toStatus}
                </span>
                <span className="text-slate-400 text-[11px]">•</span>
                <span className="text-[11px] font-mono text-slate-600 truncate">
                  By: <strong>{ev.actorEmail || 'System Officer'}</strong>
                </span>
              </div>
              {ev.notes && (
                <div className="text-[11px] text-slate-600 pt-0.5 leading-relaxed font-sans">
                  {ev.notes}
                </div>
              )}
            </div>

            <div className="text-[11px] font-mono text-slate-400 shrink-0 flex items-center gap-1 self-end sm:self-auto">
              <Clock className="w-3 h-3" />
              <span>{ev.createdAt ? new Date(ev.createdAt).toLocaleString() : 'Recent'}</span>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};

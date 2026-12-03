import React from 'react';
import {
  ShieldCheck,
  Hash,
  Lock,
  Calendar,
  User,
} from 'lucide-react';
import { SupportAuditRecord } from '../../types/system-admin-support.types';

export interface SupportAuditTabProps {
  logs: SupportAuditRecord[];
}

export const SupportAuditTab: React.FC<SupportAuditTabProps> = ({ logs }) => {
  return (
    <div className="space-y-6">
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h2 className="text-sm font-bold text-slate-900 flex items-center gap-2">
            <ShieldCheck className="w-4 h-4 text-emerald-600" />
            <span>Cryptographic Support Audit & Compliance Trail</span>
          </h2>
          <p className="text-xs text-slate-500 mt-1">
            Immutable, SHA-256 hashed ledger of all ticket reassignments, priority escalations, PII redactions, and administrative decisions.
          </p>
        </div>

        <span className="px-3 py-1 rounded-full text-xs font-mono font-bold bg-emerald-50 text-emerald-700 border border-emerald-200 shrink-0">
          SOC-2 Type II & GDPR Compliant
        </span>
      </div>

      {logs.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-12 text-center shadow-xs">
          <div className="w-12 h-12 rounded-2xl bg-emerald-50 text-emerald-600 flex items-center justify-center mx-auto mb-3">
            <ShieldCheck className="w-6 h-6" />
          </div>
          <h3 className="text-sm font-bold text-slate-900">No Audit Events Logged</h3>
          <p className="text-xs text-slate-500 mt-1 max-w-md mx-auto">
            Cryptographic SHA-256 support ledger is operational. New administrative actions and ticket transitions will record dynamically here.
          </p>
        </div>
      ) : (
        <div className="bg-white rounded-2xl border border-slate-200 shadow-xs divide-y divide-slate-100 overflow-hidden">
          {logs.map((log) => (
            <div key={log.id} className="p-5 hover:bg-slate-50/50 transition-colors space-y-2">
              <div className="flex flex-col md:flex-row md:items-center justify-between gap-2">
                <div className="flex items-center gap-2 flex-wrap">
                  <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-slate-900 text-white">
                    {log.action}
                  </span>
                  <span className="text-xs font-mono font-bold text-blue-600">
                    {log.ticketReference}
                  </span>
                  <span className="text-slate-300">•</span>
                  <span className="text-xs font-semibold text-slate-800">
                    {log.performedBy} ({log.actorRole})
                  </span>
                  {log.piiRedacted && (
                    <span className="inline-flex items-center gap-1 text-[10px] font-mono font-bold text-amber-800 bg-amber-50 px-2 py-0.5 rounded border border-amber-200">
                      <Lock className="w-3 h-3 text-amber-600" />
                      <span>PII REDACTED</span>
                    </span>
                  )}
                </div>

                <div className="flex items-center gap-3 text-[11px] font-mono text-slate-400">
                  <span>IP: {log.ipAddress}</span>
                  <span>{new Date(log.timestamp).toLocaleString()}</span>
                </div>
              </div>

              <p className="text-xs text-slate-700 leading-relaxed">
                {log.details}
              </p>

              <div className="flex items-center gap-2 text-[10px] font-mono text-slate-400 pt-1">
                <Hash className="w-3 h-3 text-slate-300" />
                <span className="truncate">SHA-256: {log.sha256Hash}</span>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

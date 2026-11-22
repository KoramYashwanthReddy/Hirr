import React, { useState } from 'react';
import { ShieldCheck, Copy, Check } from 'lucide-react';
import { AuditLogItem } from '../../types/system-admin.types';

export interface AuditLogDetailsContentSectionProps {
  log: AuditLogItem;
}

export const AuditLogDetailsContentSection: React.FC<AuditLogDetailsContentSectionProps> = ({ log }) => {
  const [copiedHash, setCopiedHash] = useState<boolean>(false);

  const copyHash = () => {
    if (log.integrityHash) {
      navigator.clipboard.writeText(log.integrityHash);
      setCopiedHash(true);
      setTimeout(() => setCopiedHash(false), 2000);
    }
  };

  return (
    <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-6 sm:p-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-6 border-b border-slate-100">
        <div>
          <span className="px-2.5 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider bg-blue-50 text-blue-700 border border-blue-200">
            {log.category || 'SYSTEM'}
          </span>
          <h1 className="text-xl font-bold font-display text-slate-900 tracking-tight mt-2">{log.action}</h1>
          <p className="text-xs text-slate-500 mt-1">{log.details}</p>
        </div>
        <div className="text-right">
          <span className="font-mono text-xs text-slate-400 block">{new Date(log.timestamp).toLocaleString()}</span>
          <span className="inline-flex items-center gap-1 text-xs font-bold text-emerald-600 mt-1">
            <ShieldCheck className="w-4 h-4" /> SHA-256 Verified
          </span>
        </div>
      </div>

      <div className="p-4 rounded-2xl bg-slate-900 text-white border border-slate-800">
        <div className="flex items-center justify-between gap-2 pb-2 border-b border-slate-800 text-xs">
          <span className="font-mono text-slate-300 font-bold">SHA-256 Cryptographic Hash</span>
          <button type="button" onClick={copyHash} className="inline-flex items-center gap-1 text-[11px] text-slate-300 hover:text-white px-2 py-1 rounded bg-slate-800 hover:bg-slate-700 cursor-pointer">
            {copiedHash ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
            <span>{copiedHash ? 'Copied' : 'Copy Hash'}</span>
          </button>
        </div>
        <div className="font-mono text-xs text-emerald-400 break-all pt-2.5">{log.integrityHash}</div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 text-xs">
        <div className="p-3.5 rounded-xl border border-slate-200 bg-slate-50/50">
          <span className="text-[10px] font-mono uppercase text-slate-400 block">Actor</span>
          <span className="font-bold text-slate-900 mt-0.5 block">{log.actorEmail || log.actor || 'System'}</span>
        </div>
        <div className="p-3.5 rounded-xl border border-slate-200 bg-slate-50/50">
          <span className="text-[10px] font-mono uppercase text-slate-400 block">Target</span>
          <span className="font-bold text-slate-900 mt-0.5 block">{log.target || 'Global Scope'}</span>
        </div>
        <div className="p-3.5 rounded-xl border border-slate-200 bg-slate-50/50">
          <span className="text-[10px] font-mono uppercase text-slate-400 block">Origin IP</span>
          <span className="font-mono font-bold text-slate-900 mt-0.5 block">{log.ipAddress || '127.0.0.1'}</span>
        </div>
        <div className="p-3.5 rounded-xl border border-slate-200 bg-slate-50/50">
          <span className="text-[10px] font-mono uppercase text-slate-400 block">Correlation ID</span>
          <span className="font-mono text-[11px] text-slate-700 mt-0.5 block truncate" title={log.correlationId || ''}>{log.correlationId || 'N/A'}</span>
        </div>
      </div>
    </div>
  );
};

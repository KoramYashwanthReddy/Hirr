import React, { useState } from 'react';
import {
  X, ShieldCheck, Copy, Check, Clock, Globe,
  Hash, User, Layers, FileCode, CheckCircle2, AlertTriangle,
} from 'lucide-react';
import { AuditLogItem } from '../../types/system-admin.types';

export interface AuditLogDetailsModalProps {
  log: AuditLogItem | null;
  onClose: () => void;
}

export const AuditLogDetailsModal: React.FC<AuditLogDetailsModalProps> = ({ log, onClose }) => {
  const [copiedHash, setCopiedHash] = useState<boolean>(false);
  const [copiedJson, setCopiedJson] = useState<boolean>(false);

  if (!log) return null;

  const copyHash = () => {
    if (log.integrityHash) {
      navigator.clipboard.writeText(log.integrityHash);
      setCopiedHash(true);
      setTimeout(() => setCopiedHash(false), 2000);
    }
  };

  const copyJson = () => {
    navigator.clipboard.writeText(JSON.stringify(log, null, 2));
    setCopiedJson(true);
    setTimeout(() => setCopiedJson(false), 2000);
  };

  const formattedTime = new Date(log.timestamp).toLocaleString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  });

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 sm:p-6 bg-slate-900/50 backdrop-blur-xs">
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xl max-w-2xl w-full max-h-[90vh] flex flex-col overflow-hidden animate-in fade-in zoom-in-95 duration-200">
        {/* 1. Modal Header */}
        <div className="p-5 sm:p-6 border-b border-slate-100 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-blue-50 text-blue-600 border border-blue-200 flex items-center justify-center shrink-0">
              <ShieldCheck className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="font-display font-bold text-base text-slate-900">
                  {log.eventRef || `Audit Event #${log.id}`}
                </h3>
                <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-bold bg-blue-50 text-blue-700 border border-blue-200">
                  {log.category || 'SYSTEM'}
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-0.5 font-mono">{formattedTime}</p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* 2. Scrollable Body */}
        <div className="p-5 sm:p-6 overflow-y-auto space-y-5 text-xs">
          {/* Action & Details */}
          <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200/80">
            <div className="text-[10px] font-mono font-bold uppercase tracking-wider text-slate-400">
              Action Description
            </div>
            <div className="font-bold text-slate-900 text-sm mt-1">{log.action}</div>
            <p className="text-xs text-slate-600 mt-1">{log.details || 'No additional details provided.'}</p>
          </div>

          {/* Cryptographic Proof: SHA-256 Hash */}
          <div className="p-4 rounded-2xl bg-slate-900 text-white border border-slate-800">
            <div className="flex items-center justify-between gap-2 pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Hash className="w-4 h-4 text-emerald-400" />
                <span className="text-[11px] font-bold uppercase tracking-wider font-display text-slate-300">
                  SHA-256 Cryptographic Hash
                </span>
              </div>
              <button
                type="button"
                onClick={copyHash}
                className="inline-flex items-center gap-1 text-[11px] text-slate-300 hover:text-white px-2 py-1 rounded bg-slate-800 hover:bg-slate-700 cursor-pointer transition-colors"
              >
                {copiedHash ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                <span>{copiedHash ? 'Copied' : 'Copy Hash'}</span>
              </button>
            </div>
            <div className="font-mono text-[11px] text-emerald-400 break-all pt-2.5 leading-relaxed">
              {log.integrityHash || '0000000000000000000000000000000000000000000000000000000000000000'}
            </div>
          </div>

          {/* Actor & Target Grid */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div className="p-3.5 rounded-xl border border-slate-200 bg-white">
              <span className="text-[10px] font-mono uppercase text-slate-400 block">Actor Identity</span>
              <strong className="text-slate-900 text-xs mt-0.5 block">{log.actorEmail || log.actor || 'System'}</strong>
              <div className="text-[11px] text-slate-500 mt-1">Role: <span className="font-mono text-slate-700">{log.actorRole || 'System'}</span></div>
              {log.actorId && <div className="text-[11px] text-slate-400 font-mono">User ID: #{log.actorId}</div>}
            </div>

            <div className="p-3.5 rounded-xl border border-slate-200 bg-white">
              <span className="text-[10px] font-mono uppercase text-slate-400 block">Target / Subject</span>
              <strong className="text-slate-900 text-xs mt-0.5 block">{log.target || log.targetEmail || 'System Scope'}</strong>
              {log.targetId && <div className="text-[11px] text-slate-400 font-mono mt-1">Target ID: #{log.targetId}</div>}
            </div>
          </div>

          {/* Network & Tracing Grid */}
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="p-3 rounded-xl border border-slate-100 bg-slate-50">
              <span className="text-[10px] font-mono uppercase text-slate-400 block">Origin IP</span>
              <span className="font-mono font-bold text-slate-800 text-xs mt-0.5 block">{log.ipAddress || '127.0.0.1'}</span>
            </div>
            <div className="p-3 rounded-xl border border-slate-100 bg-slate-50">
              <span className="text-[10px] font-mono uppercase text-slate-400 block">Result / Status</span>
              <span className="font-bold text-emerald-700 text-xs mt-0.5 block">{log.result || 'SUCCESS'}</span>
            </div>
            <div className="p-3 rounded-xl border border-slate-100 bg-slate-50">
              <span className="text-[10px] font-mono uppercase text-slate-400 block">Tenant ID</span>
              <span className="font-mono text-slate-700 text-xs mt-0.5 block">{log.tenantId ? `#${log.tenantId}` : 'Global'}</span>
            </div>
          </div>

          {/* Distributed Trace Context */}
          {log.correlationId && (
            <div className="p-3 rounded-xl border border-slate-200 bg-slate-50 flex items-center justify-between gap-2 font-mono text-[11px]">
              <span className="text-slate-500 truncate">Correlation: <strong className="text-slate-800">{log.correlationId}</strong></span>
              <span className="px-2 py-0.5 rounded text-[10px] bg-slate-200 text-slate-700 font-bold">W3C Trace</span>
            </div>
          )}

          {/* Sanitized Metadata Viewer */}
          {log.sanitizedMetadata && log.sanitizedMetadata !== '{}' && (
            <div className="p-4 rounded-2xl border border-slate-200 bg-slate-50">
              <div className="text-[10px] font-mono font-bold uppercase text-slate-400 mb-2">Event Metadata</div>
              <pre className="font-mono text-[11px] text-slate-700 bg-white p-3 rounded-xl border border-slate-200 overflow-x-auto">
                {log.sanitizedMetadata}
              </pre>
            </div>
          )}
        </div>

        {/* 3. Modal Footer */}
        <div className="p-4 sm:p-5 border-t border-slate-100 bg-slate-50/50 flex items-center justify-between gap-3">
          <button
            type="button"
            onClick={copyJson}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-slate-200 bg-white text-slate-600 hover:text-blue-600 text-xs font-semibold cursor-pointer shadow-2xs"
          >
            {copiedJson ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <FileCode className="w-3.5 h-3.5" />}
            <span>{copiedJson ? 'Copied Full JSON' : 'Copy JSON'}</span>
          </button>

          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-xs font-bold transition-all cursor-pointer"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};

import React, { useState } from 'react';
import {
  Shield, CheckCircle2, AlertTriangle, XCircle, Copy, Check,
  ExternalLink, Hash, Globe, Clock, ArrowRight, Activity,
} from 'lucide-react';
import { AuditLogItem } from '../../types/system-admin.types';

export interface AuditLogCardProps {
  log: AuditLogItem;
  onSelect: (log: AuditLogItem) => void;
}

export const AuditLogCard: React.FC<AuditLogCardProps> = ({ log, onSelect }) => {
  const [isHovered, setIsHovered] = useState<boolean>(false);
  const [copiedHash, setCopiedHash] = useState<boolean>(false);

  const isSuccess = log.result === 'SUCCESS';
  const isCritical = log.severity === 'CRITICAL' || log.severity === 'ERROR';
  const isWarning = log.severity === 'WARNING';

  const copyHash = (e: React.MouseEvent) => {
    e.stopPropagation();
    if (log.integrityHash) {
      navigator.clipboard.writeText(log.integrityHash);
      setCopiedHash(true);
      setTimeout(() => setCopiedHash(false), 2000);
    }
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
    <div
      onMouseEnter={() => setIsHovered(true)}
      onMouseLeave={() => setIsHovered(false)}
      onClick={() => onSelect(log)}
      className={`group relative bg-white rounded-2xl border transition-all duration-300 cursor-pointer overflow-hidden ${
        isHovered
          ? 'border-blue-400 shadow-lg shadow-blue-500/10 -translate-y-0.5'
          : 'border-slate-200/90 shadow-2xs hover:border-slate-300'
      }`}
    >
      {/* Top Accent bar based on severity */}
      <div className={`h-1 w-full ${
        isCritical ? 'bg-rose-500' : isWarning ? 'bg-amber-500' : 'bg-blue-600'
      }`} />

      <div className="p-4 sm:p-5">
        {/* 1. Header: Event Ref, Category, Timestamp, Result */}
        <div className="flex items-center justify-between gap-3 pb-3 border-b border-slate-100 flex-wrap">
          <div className="flex items-center gap-2">
            <span className="font-mono text-xs font-bold text-slate-800 bg-slate-100 px-2 py-0.5 rounded-lg border border-slate-200">
              {log.eventRef || `AUD-#${log.id}`}
            </span>
            <span className="px-2 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider bg-blue-50 text-blue-700 border border-blue-200/60">
              {log.category || 'SYSTEM'}
            </span>
          </div>

          <div className="flex items-center gap-2 text-xs">
            <span className="text-[11px] font-mono text-slate-400 flex items-center gap-1">
              <Clock className="w-3 h-3 text-slate-400" />
              {formattedTime}
            </span>

            <span className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-bold ${
              isSuccess
                ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                : 'bg-rose-50 text-rose-700 border border-rose-200'
            }`}>
              {isSuccess ? <CheckCircle2 className="w-3 h-3 text-emerald-600" /> : <XCircle className="w-3 h-3 text-rose-600" />}
              {log.result || 'RECORDED'}
            </span>
          </div>
        </div>

        {/* 2. Core Body: Action, Actor, Target */}
        <div className="py-3">
          <div className="flex items-baseline justify-between gap-2">
            <h3 className="font-display font-bold text-sm text-slate-900 group-hover:text-blue-600 transition-colors">
              {log.action}
            </h3>
            {log.severity && (
              <span className={`text-[9px] font-bold uppercase tracking-wider px-1.5 py-0.5 rounded ${
                isCritical
                  ? 'bg-rose-100 text-rose-700'
                  : isWarning
                  ? 'bg-amber-100 text-amber-700'
                  : 'bg-slate-100 text-slate-600'
              }`}>
                {log.severity}
              </span>
            )}
          </div>

          <p className="text-xs text-slate-600 mt-1 line-clamp-2">
            {log.details || 'System event executed.'}
          </p>

          <div className="flex items-center gap-4 text-xs text-slate-500 mt-3 flex-wrap">
            <div>
              <span className="text-[10px] uppercase font-mono text-slate-400 block">Actor:</span>
              <strong className="text-slate-800 font-medium">{log.actorEmail || log.actor || 'System'}</strong>
            </div>

            {log.target && (
              <div>
                <span className="text-[10px] uppercase font-mono text-slate-400 block">Target:</span>
                <span className="text-slate-700 font-medium">{log.target}</span>
              </div>
            )}
          </div>
        </div>

        {/* 3. Smooth Hover Expansion: SHA-256 Hash, IP, Tracing */}
        <div
          className={`grid transition-all duration-300 ease-in-out ${
            isHovered ? 'grid-rows-[1fr] opacity-100 pt-3 border-t border-slate-100 mt-2' : 'grid-rows-[0fr] opacity-0'
          }`}
        >
          <div className="overflow-hidden space-y-2.5">
            {/* SHA-256 Hash pill with copy button */}
            {log.integrityHash && (
              <div className="flex items-center justify-between gap-2 p-2 rounded-xl bg-slate-50 border border-slate-200/80 text-[11px] font-mono">
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <Hash className="w-3.5 h-3.5 text-blue-600 shrink-0" />
                  <span className="truncate" title={log.integrityHash}>
                    {log.integrityHash.slice(0, 16)}...{log.integrityHash.slice(-12)}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={copyHash}
                  title="Copy SHA-256 Hash"
                  className="p-1 rounded text-slate-500 hover:text-blue-600 hover:bg-white transition-colors cursor-pointer shrink-0"
                >
                  {copiedHash ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                </button>
              </div>
            )}

            {/* IP and Correlation ID */}
            <div className="flex items-center justify-between text-[11px] text-slate-500 font-mono">
              <span className="flex items-center gap-1">
                <Globe className="w-3 h-3 text-slate-400" />
                IP: {log.ipAddress || '127.0.0.1'}
              </span>

              {log.correlationId && (
                <span className="truncate max-w-[150px]" title={log.correlationId}>
                  Corr: {log.correlationId.slice(0, 8)}...
                </span>
              )}
            </div>

            {/* Click CTA */}
            <div className="flex items-center justify-end gap-1 text-xs font-bold text-blue-600 pt-1">
              <span>Inspect Audit Dossier</span>
              <ArrowRight className="w-3.5 h-3.5 transition-transform group-hover:translate-x-1" />
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

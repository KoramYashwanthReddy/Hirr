import React, { useState } from 'react';
import {
  ShieldCheck, CheckCircle2, XCircle, AlertTriangle, Copy, Check,
  ExternalLink, Hash, Globe, Clock, ArrowRight, Activity, Eye,
} from 'lucide-react';
import { AuditLogItem } from '../../types/system-admin.types';

export interface AuditLogListItemProps {
  log: AuditLogItem;
  onSelect: (log: AuditLogItem) => void;
}

export const AuditLogListItem: React.FC<AuditLogListItemProps> = ({ log, onSelect }) => {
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
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  });

  return (
    <tr
      onMouseEnter={() => setIsHovered(true)}
      onMouseLeave={() => setIsHovered(false)}
      onClick={() => onSelect(log)}
      className={`group transition-colors duration-150 cursor-pointer border-b border-slate-100 ${
        isHovered ? 'bg-blue-50/40' : 'hover:bg-slate-50/70'
      }`}
    >
      {/* 1. Event Ref & Timestamp */}
      <td className="py-3.5 px-4 align-top whitespace-nowrap">
        <div className="flex items-center gap-2">
          <span className="font-mono text-[11px] font-bold text-slate-900 bg-slate-100 group-hover:bg-blue-100/60 px-2 py-0.5 rounded-md border border-slate-200 transition-colors">
            {log.eventRef || `AUD-#${log.id}`}
          </span>
        </div>
        <div className="flex items-center gap-1 text-[11px] font-mono text-slate-400 mt-1">
          <Clock className="w-3 h-3 text-slate-400 shrink-0" />
          <span>{formattedTime}</span>
        </div>
      </td>

      {/* 2. Action & Details */}
      <td className="py-3.5 px-4 align-top">
        <div className="flex items-center gap-2">
          <span className="font-display font-bold text-xs text-slate-900 group-hover:text-blue-600 transition-colors">
            {log.action}
          </span>
          {log.severity && (
            <span className={`text-[9px] font-bold uppercase tracking-wider px-1.5 py-0.2 rounded ${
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
        <p className="text-[11px] text-slate-500 mt-0.5 line-clamp-1 max-w-md">
          {log.details || 'System event executed.'}
        </p>

        {/* Dynamic hover telemetry sub-row */}
        {isHovered && (
          <div className="flex items-center gap-3 text-[10px] font-mono text-slate-400 mt-1 animate-in fade-in duration-150">
            <span className="flex items-center gap-1 text-slate-600">
              <Globe className="w-3 h-3 text-slate-400" />
              IP: {log.ipAddress || '127.0.0.1'}
            </span>
            {log.correlationId && (
              <span className="text-slate-500">
                Trace: {log.correlationId.slice(0, 10)}...
              </span>
            )}
          </div>
        )}
      </td>

      {/* 3. Category */}
      <td className="py-3.5 px-4 align-top whitespace-nowrap">
        <span className="px-2 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider bg-slate-100 text-slate-700 border border-slate-200">
          {log.category || 'SYSTEM'}
        </span>
      </td>

      {/* 4. Actor & Target */}
      <td className="py-3.5 px-4 align-top text-xs">
        <div className="font-medium text-slate-800 text-[11px] truncate max-w-[180px]" title={log.actorEmail || log.actor || ''}>
          {log.actorEmail || log.actor || 'System'}
        </div>
        {log.target && (
          <div className="text-[11px] text-slate-400 truncate max-w-[180px] mt-0.5" title={log.target}>
            &rarr; {log.target}
          </div>
        )}
      </td>

      {/* 5. Result Pill */}
      <td className="py-3.5 px-4 align-top whitespace-nowrap">
        <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[10px] font-bold ${
          isSuccess
            ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
            : 'bg-rose-50 text-rose-700 border border-rose-200'
        }`}>
          {isSuccess ? <CheckCircle2 className="w-3 h-3 text-emerald-600" /> : <XCircle className="w-3 h-3 text-rose-600" />}
          {log.result || 'RECORDED'}
        </span>
      </td>

      {/* 6. Cryptographic Hash with Copy */}
      <td className="py-3.5 px-4 align-top whitespace-nowrap text-right">
        {log.integrityHash ? (
          <div className="inline-flex items-center gap-1.5 p-1 rounded-lg bg-slate-100 group-hover:bg-white border border-slate-200/90 text-[10px] font-mono transition-colors">
            <Hash className="w-3 h-3 text-blue-600" />
            <span className="text-slate-600">
              {log.integrityHash.slice(0, 6)}...{log.integrityHash.slice(-4)}
            </span>
            <button
              type="button"
              onClick={copyHash}
              title="Copy SHA-256 Hash"
              className="p-1 rounded text-slate-400 hover:text-blue-600 hover:bg-slate-50 transition-colors cursor-pointer"
            >
              {copiedHash ? <Check className="w-3 h-3 text-emerald-600" /> : <Copy className="w-3 h-3" />}
            </button>
          </div>
        ) : (
          <span className="text-[10px] font-mono text-slate-300">N/A</span>
        )}
      </td>

      {/* 7. Action Button */}
      <td className="py-3.5 px-4 align-top whitespace-nowrap text-right">
        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            onSelect(log);
          }}
          className="inline-flex items-center gap-1 px-2.5 py-1 rounded-xl text-xs font-bold text-slate-600 hover:text-blue-600 hover:bg-blue-50 transition-all cursor-pointer border border-transparent hover:border-blue-200"
        >
          <Eye className="w-3.5 h-3.5" />
          <span>Inspect</span>
        </button>
      </td>
    </tr>
  );
};

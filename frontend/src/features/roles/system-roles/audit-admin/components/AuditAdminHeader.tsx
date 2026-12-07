import React from 'react';
import { FileCode, RefreshCw } from 'lucide-react';
import { TamperProofChainState } from '../types/audit-admin.types';
import { auditAdminStyles } from '../styles/audit-admin.styles';

interface AuditAdminHeaderProps {
  chainState: TamperProofChainState | null;
  isLoading: boolean;
  onRefresh: () => void;
}

export const AuditAdminHeader: React.FC<AuditAdminHeaderProps> = ({
  chainState,
  isLoading,
  onRefresh,
}) => {
  return (
    <div className={auditAdminStyles.headerBanner}>
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-emerald-400">
            <FileCode className="w-4 h-4" />
            <span>Cryptographic Platform Audit &amp; Journal</span>
            <span className="text-slate-500">&bull;</span>
            <span className="text-slate-300">Role: AUDIT_ADMIN</span>
          </div>

          <h1 className="text-2xl font-bold font-display tracking-tight text-white mt-1.5 flex items-center gap-3">
            <span>Audit Trail &amp; Integrity Checks</span>
          </h1>

          <p className="text-xs text-slate-300 mt-1.5 max-w-2xl leading-relaxed">
            {chainState ? `${chainState.totalAuditedEvents.toLocaleString()} recorded events · Sequence ${chainState.currentSequence}`
              : 'Audit summary unavailable'}
          </p>
        </div>

        <div className="flex items-center gap-3 self-end md:self-center">
          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/20 text-white border border-white/20 transition-all cursor-pointer disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-emerald-400 ${isLoading ? 'animate-spin' : ''}`} />
            <span>{isLoading ? 'Loading...' : 'Refresh Journal'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};

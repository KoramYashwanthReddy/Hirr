import React from 'react';
import { ScrollText, RefreshCw, Shield, Layers } from 'lucide-react';

export interface AuditHeaderSectionProps {
  totalLogs: number;
  isLoading: boolean;
  onRefresh: () => void;
}

export const AuditHeaderSection: React.FC<AuditHeaderSectionProps> = ({
  totalLogs,
  isLoading,
  onRefresh,
}) => {
  return (
    <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-1 border-b border-slate-100">
      <div>
        <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-blue-600">
          <Shield className="w-4 h-4" />
          <span>Security &bull; Compliance &bull; System Admin</span>
        </div>
        <h1 className="text-2xl font-bold font-display text-slate-900 tracking-tight mt-1">
          Cryptographic Audit Trail
        </h1>
        <p className="text-xs text-slate-500 mt-1 max-w-2xl">
          Immutable, SHA-256 cryptographically chained audit log of all administrative actions, authentication attempts, and tenant lifecycle events.
        </p>
      </div>

      <div className="flex items-center gap-3">
        <div className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-xl bg-white border border-slate-200/90 shadow-2xs text-xs font-semibold text-slate-700">
          <Layers className="w-3.5 h-3.5 text-blue-600" />
          <span>{totalLogs} Ledger Events</span>
        </div>

        <button
          type="button"
          onClick={onRefresh}
          disabled={isLoading}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 active:bg-blue-800 text-white text-xs font-semibold transition-all shadow-sm hover:shadow cursor-pointer disabled:opacity-50"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
          <span>Sync Ledger</span>
        </button>
      </div>
    </div>
  );
};

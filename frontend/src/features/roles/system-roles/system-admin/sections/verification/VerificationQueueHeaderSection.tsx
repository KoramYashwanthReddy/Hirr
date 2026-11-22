import React from 'react';
import { ShieldCheck, RefreshCw, Layers } from 'lucide-react';

export interface VerificationQueueHeaderSectionProps {
  totalItems: number;
  isLoading: boolean;
  onRefresh: () => void;
}

export const VerificationQueueHeaderSection: React.FC<VerificationQueueHeaderSectionProps> = ({
  totalItems,
  isLoading,
  onRefresh,
}) => {
  return (
    <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-1 border-b border-slate-100">
      <div>
        <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-blue-600">
          <ShieldCheck className="w-4 h-4" />
          <span>Platform Governance &bull; System Admin</span>
        </div>
        <h1 className="text-2xl font-bold font-display text-slate-900 tracking-tight mt-1">
          Company Verification Queue (KYB)
        </h1>
        <p className="text-xs text-slate-500 mt-1 max-w-2xl">
          Automated multi-signal corporate identity verification, anti-fraud evaluation, and manual compliance adjudication console.
        </p>
      </div>

      <div className="flex items-center gap-3">
        <div className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-xl bg-white border border-slate-200/90 shadow-2xs text-xs font-semibold text-slate-700">
          <Layers className="w-3.5 h-3.5 text-blue-600" />
          <span>{totalItems} Cases in Queue</span>
        </div>

        <button
          type="button"
          onClick={onRefresh}
          disabled={isLoading}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 active:bg-blue-800 text-white text-xs font-semibold transition-all shadow-sm hover:shadow cursor-pointer disabled:opacity-50"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
          <span>Sync Queue</span>
        </button>
      </div>
    </div>
  );
};

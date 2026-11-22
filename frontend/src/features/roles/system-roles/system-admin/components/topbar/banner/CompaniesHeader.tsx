import React from 'react';
import { Building2, RefreshCw } from 'lucide-react';

export interface CompaniesHeaderProps {
  totalCount: number;
  isLoading: boolean;
  onRefresh: () => void;
}

export const CompaniesHeader: React.FC<CompaniesHeaderProps> = ({
  totalCount,
  isLoading,
  onRefresh,
}) => {
  return (
    <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 pb-1">
      <div>
        <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-blue-600">
          <Building2 className="w-4 h-4" />
          <span>Platform Directory</span>
          <span className="text-slate-300">&bull;</span>
          <span className="text-slate-500">System Admin</span>
        </div>

        <h1 className="text-2xl font-bold font-display tracking-tight text-slate-900 mt-1 flex items-center gap-3">
          <span>Companies Directory</span>
        </h1>

        <p className="text-xs text-slate-500 mt-1 max-w-2xl leading-relaxed font-medium">
          Complete registry of registered employer organizations, staffing firms, and multi-tenant workspaces.
        </p>
      </div>

      <div className="flex items-center gap-3 self-end sm:self-center">
        <div className="flex items-center gap-2 text-xs text-slate-700 bg-white px-3.5 py-2 rounded-xl border border-slate-200 font-bold shadow-xs">
          <Building2 className="w-4 h-4 text-blue-600" />
          <span>{isLoading ? '...' : totalCount.toLocaleString()} Total Companies</span>
        </div>

        <button
          type="button"
          onClick={onRefresh}
          disabled={isLoading}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-semibold bg-blue-600 hover:bg-blue-700 text-white transition-colors cursor-pointer disabled:opacity-50 shadow-xs shadow-blue-600/20"
        >
          <RefreshCw className={`w-3.5 h-3.5 text-white ${isLoading ? 'animate-spin' : ''}`} />
          <span>{isLoading ? 'Syncing...' : 'Sync Companies'}</span>
        </button>
      </div>
    </div>
  );
};

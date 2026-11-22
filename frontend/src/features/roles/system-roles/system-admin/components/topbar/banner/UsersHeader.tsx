import React from 'react';
import { Users, RefreshCw } from 'lucide-react';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export interface UsersHeaderProps {
  totalCount: number;
  isLoading: boolean;
  onRefresh: () => void;
}

export const UsersHeader: React.FC<UsersHeaderProps> = ({
  totalCount,
  isLoading,
  onRefresh,
}) => {
  return (
    <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 pb-1">
      <div>
        <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-blue-600">
          <Users className="w-4 h-4" />
          <span>Platform Directory</span>
          <span className="text-slate-300">&bull;</span>
          <span className="text-slate-500">System Admin</span>
        </div>

        <h1 className="text-2xl font-bold font-display tracking-tight text-slate-900 mt-1 flex items-center gap-3">
          <span>Users Directory</span>
        </h1>

        <p className="text-xs text-slate-500 mt-1 max-w-2xl leading-relaxed font-medium">
          Complete registry of all candidate, recruiter, employer, and administrator accounts in the platform.
        </p>
      </div>

      <div className="flex items-center gap-3 self-end sm:self-center">
        <div className="flex items-center gap-2 text-xs text-slate-700 bg-white px-3.5 py-2 rounded-xl border border-slate-200 font-bold shadow-xs">
          <Users className="w-4 h-4 text-blue-600" />
          <span>{isLoading ? '...' : totalCount.toLocaleString()} Total Users</span>
        </div>

        <button
          type="button"
          onClick={onRefresh}
          disabled={isLoading}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-semibold bg-blue-600 hover:bg-blue-700 text-white transition-colors cursor-pointer disabled:opacity-50 shadow-xs shadow-blue-600/20"
        >
          <RefreshCw className={`w-3.5 h-3.5 text-white ${isLoading ? 'animate-spin' : ''}`} />
          <span>{isLoading ? 'Syncing...' : 'Sync Users'}</span>
        </button>
      </div>
    </div>
  );
};

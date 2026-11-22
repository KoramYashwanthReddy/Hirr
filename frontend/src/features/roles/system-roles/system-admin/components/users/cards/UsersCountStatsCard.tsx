import React from 'react';
import { Users, UserCheck, ShieldCheck, UserMinus } from 'lucide-react';

export interface UsersCountStatsCardProps {
  totalCount: number;
  filteredCount: number;
  activeCount?: number;
  adminCount?: number;
  isLoading?: boolean;
}

export const UsersCountStatsCard: React.FC<UsersCountStatsCardProps> = ({
  totalCount,
  filteredCount,
  activeCount,
  adminCount,
  isLoading,
}) => {
  const activeDisplay = activeCount !== undefined ? activeCount : totalCount;
  const adminDisplay = adminCount !== undefined ? adminCount : 0;

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
      <div className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-xs hover:border-blue-200 transition-all">
        <div className="flex items-center justify-between">
          <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">
            Total Users Count
          </span>
          <div className="p-1.5 rounded-lg bg-blue-50 text-blue-600 border border-blue-100/80">
            <Users className="w-3.5 h-3.5" />
          </div>
        </div>
        <div className="mt-1.5 flex items-baseline gap-2">
          <span className="text-2xl font-bold font-display text-slate-900 tracking-tight">
            {isLoading ? '...' : totalCount.toLocaleString()}
          </span>
          <span className="text-[10px] font-medium text-emerald-600 bg-emerald-50 px-1.5 py-0.5 rounded border border-emerald-100">
            Registered
          </span>
        </div>
        <p className="text-[11px] font-medium text-slate-400 mt-1 truncate">
          Across all platform roles
        </p>
      </div>

      <div className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-xs hover:border-emerald-200 transition-all">
        <div className="flex items-center justify-between">
          <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">
            Active Accounts
          </span>
          <div className="p-1.5 rounded-lg bg-emerald-50 text-emerald-600 border border-emerald-100/80">
            <UserCheck className="w-3.5 h-3.5" />
          </div>
        </div>
        <div className="mt-1.5 flex items-baseline gap-2">
          <span className="text-2xl font-bold font-display text-slate-900 tracking-tight">
            {isLoading ? '...' : activeDisplay.toLocaleString()}
          </span>
          <span className="text-[10px] font-medium text-emerald-600 bg-emerald-50 px-1.5 py-0.5 rounded border border-emerald-100">
            Active
          </span>
        </div>
        <p className="text-[11px] font-medium text-slate-400 mt-1 truncate">
          Verified authentication credentials
        </p>
      </div>

      <div className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-xs hover:border-indigo-200 transition-all">
        <div className="flex items-center justify-between">
          <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">
            Enterprise Admins
          </span>
          <div className="p-1.5 rounded-lg bg-indigo-50 text-indigo-600 border border-indigo-100/80">
            <ShieldCheck className="w-3.5 h-3.5" />
          </div>
        </div>
        <div className="mt-1.5 flex items-baseline gap-2">
          <span className="text-2xl font-bold font-display text-slate-900 tracking-tight">
            {isLoading ? '...' : adminDisplay.toLocaleString()}
          </span>
          <span className="text-[10px] font-medium text-indigo-600 bg-indigo-50 px-1.5 py-0.5 rounded border border-indigo-100">
            Admin
          </span>
        </div>
        <p className="text-[11px] font-medium text-slate-400 mt-1 truncate">
          Admins, recruiters &amp; managers
        </p>
      </div>

      <div className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-xs hover:border-slate-300 transition-all">
        <div className="flex items-center justify-between">
          <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">
            Showing in View
          </span>
          <div className="p-1.5 rounded-lg bg-slate-50 text-slate-600 border border-slate-200">
            <UserMinus className="w-3.5 h-3.5" />
          </div>
        </div>
        <div className="mt-1.5 flex items-baseline gap-2">
          <span className="text-2xl font-bold font-display text-slate-900 tracking-tight">
            {isLoading ? '...' : filteredCount.toLocaleString()}
          </span>
          <span className="text-[10px] font-medium text-slate-500 bg-slate-100 px-1.5 py-0.5 rounded border border-slate-200">
            Filtered
          </span>
        </div>
        <p className="text-[11px] font-medium text-slate-400 mt-1 truncate">
          Matched by current filters
        </p>
      </div>
    </div>
  );
};

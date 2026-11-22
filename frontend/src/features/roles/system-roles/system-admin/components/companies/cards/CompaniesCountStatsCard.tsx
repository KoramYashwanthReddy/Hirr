import React from 'react';
import { Building2, ShieldCheck, Clock, Layers } from 'lucide-react';

export interface CompaniesCountStatsCardProps {
  totalCount: number;
  filteredCount: number;
  verifiedCount?: number;
  pendingCount?: number;
  isLoading?: boolean;
}

export const CompaniesCountStatsCard: React.FC<CompaniesCountStatsCardProps> = ({
  totalCount,
  filteredCount,
  verifiedCount,
  pendingCount,
  isLoading,
}) => {
  const verifiedDisplay = verifiedCount !== undefined ? verifiedCount : totalCount;
  const pendingDisplay = pendingCount !== undefined ? pendingCount : 0;

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
      <div className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-xs hover:border-blue-200 transition-all">
        <div className="flex items-center justify-between">
          <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">
            Total Companies
          </span>
          <div className="p-1.5 rounded-lg bg-blue-50 text-blue-600 border border-blue-100/80">
            <Building2 className="w-3.5 h-3.5" />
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
          Multi-tenant employer workspaces
        </p>
      </div>

      <div className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-xs hover:border-emerald-200 transition-all">
        <div className="flex items-center justify-between">
          <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">
            Verified Enterprises
          </span>
          <div className="p-1.5 rounded-lg bg-emerald-50 text-emerald-600 border border-emerald-100/80">
            <ShieldCheck className="w-3.5 h-3.5" />
          </div>
        </div>
        <div className="mt-1.5 flex items-baseline gap-2">
          <span className="text-2xl font-bold font-display text-slate-900 tracking-tight">
            {isLoading ? '...' : verifiedDisplay.toLocaleString()}
          </span>
          <span className="text-[10px] font-medium text-emerald-600 bg-emerald-50 px-1.5 py-0.5 rounded border border-emerald-100">
            KYB Validated
          </span>
        </div>
        <p className="text-[11px] font-medium text-slate-400 mt-1 truncate">
          Passed compliance check
        </p>
      </div>

      <div className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-xs hover:border-amber-200 transition-all">
        <div className="flex items-center justify-between">
          <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">
            Pending Review
          </span>
          <div className="p-1.5 rounded-lg bg-amber-50 text-amber-600 border border-amber-100/80">
            <Clock className="w-3.5 h-3.5" />
          </div>
        </div>
        <div className="mt-1.5 flex items-baseline gap-2">
          <span className="text-2xl font-bold font-display text-slate-900 tracking-tight">
            {isLoading ? '...' : pendingDisplay.toLocaleString()}
          </span>
          <span className="text-[10px] font-medium text-amber-700 bg-amber-50 px-1.5 py-0.5 rounded border border-amber-200">
            Action Queue
          </span>
        </div>
        <p className="text-[11px] font-medium text-slate-400 mt-1 truncate">
          Awaiting verification approval
        </p>
      </div>

      <div className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-xs hover:border-slate-300 transition-all">
        <div className="flex items-center justify-between">
          <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">
            Showing in View
          </span>
          <div className="p-1.5 rounded-lg bg-slate-50 text-slate-600 border border-slate-200">
            <Layers className="w-3.5 h-3.5" />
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

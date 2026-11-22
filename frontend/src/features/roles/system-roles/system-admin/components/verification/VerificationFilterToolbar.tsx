import React from 'react';
import { Search, Filter, ShieldAlert } from 'lucide-react';

export interface VerificationFilterToolbarProps {
  search: string;
  statusFilter: string;
  riskFilter: string;
  onSearchChange: (s: string) => void;
  onStatusChange: (status: string) => void;
  onRiskChange: (risk: string) => void;
}

export const VerificationFilterToolbar: React.FC<VerificationFilterToolbarProps> = ({
  search,
  statusFilter,
  riskFilter,
  onSearchChange,
  onStatusChange,
  onRiskChange,
}) => {
  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-3 sm:p-4 flex flex-col md:flex-row items-center justify-between gap-3">
      {/* Search Bar Input */}
      <div className="relative w-full md:max-w-md">
        <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
        <input
          type="text"
          value={search}
          onChange={(e) => onSearchChange(e.target.value)}
          placeholder="Search by company name, domain, owner email..."
          className="w-full pl-10 pr-4 py-2 rounded-xl border border-slate-200 bg-slate-50/50 hover:bg-white focus:bg-white text-xs font-medium text-slate-800 placeholder-slate-400 focus:outline-hidden focus:ring-2 focus:ring-blue-600/20 focus:border-blue-600 transition-all"
        />
      </div>

      {/* Filter Select Dropdowns */}
      <div className="flex items-center gap-2.5 w-full md:w-auto">
        <div className="flex items-center gap-1.5 text-xs text-slate-500 font-semibold shrink-0">
          <Filter className="w-3.5 h-3.5 text-slate-400" />
          <span>Status:</span>
        </div>
        <select
          value={statusFilter}
          onChange={(e) => onStatusChange(e.target.value)}
          className="px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-bold text-slate-700 cursor-pointer focus:outline-hidden focus:border-blue-600 shadow-2xs"
        >
          <option value="ALL">All Statuses</option>
          <option value="UNDER_REVIEW">Under Review</option>
          <option value="SUBMITTED">Submitted</option>
          <option value="ACTION_REQUIRED">Action Required</option>
          <option value="APPROVED">Approved</option>
          <option value="REJECTED">Rejected</option>
        </select>

        <div className="flex items-center gap-1.5 text-xs text-slate-500 font-semibold shrink-0 ml-2">
          <ShieldAlert className="w-3.5 h-3.5 text-slate-400" />
          <span>Risk:</span>
        </div>
        <select
          value={riskFilter}
          onChange={(e) => onRiskChange(e.target.value)}
          className="px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-bold text-slate-700 cursor-pointer focus:outline-hidden focus:border-blue-600 shadow-2xs"
        >
          <option value="ALL">All Risk Levels</option>
          <option value="LOW">Low Risk</option>
          <option value="MEDIUM">Medium Risk</option>
          <option value="HIGH">High Risk</option>
        </select>
      </div>
    </div>
  );
};

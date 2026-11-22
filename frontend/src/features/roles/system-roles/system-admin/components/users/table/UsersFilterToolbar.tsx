import React from 'react';
import { Search, Filter } from 'lucide-react';

export interface UsersFilterToolbarProps {
  query: string;
  roleFilter: string;
  statusFilter: string;
  onSearch: (q: string) => void;
  onRoleFilter: (r: string) => void;
  onStatusFilter: (s: string) => void;
}

export const UsersFilterToolbar: React.FC<UsersFilterToolbarProps> = ({
  query,
  roleFilter,
  statusFilter,
  onSearch,
  onRoleFilter,
  onStatusFilter,
}) => {
  return (
    <div className="bg-white rounded-2xl p-4 border border-slate-200/90 shadow-xs flex flex-col sm:flex-row items-center justify-between gap-3">
      <div className="relative w-full sm:w-80">
        <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
        <input
          type="text"
          value={query}
          onChange={(e) => onSearch(e.target.value)}
          placeholder="Search by name, email, or company..."
          className="w-full pl-9 pr-10 py-2 rounded-xl text-xs font-medium border border-slate-200 bg-slate-50 focus:bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 text-slate-900"
        />
        <kbd className="absolute right-2.5 top-1/2 -translate-y-1/2 px-1.5 py-0.5 text-[10px] font-mono font-medium text-slate-400 bg-white border border-slate-200 rounded shadow-2xs pointer-events-none">
          ⌘K
        </kbd>
      </div>

      <div className="flex flex-wrap items-center gap-2.5 w-full sm:w-auto">
        <div className="flex items-center gap-1.5 text-xs text-slate-600 font-semibold">
          <Filter className="w-3.5 h-3.5 text-slate-400" />
          <span>Role:</span>
          <select
            value={roleFilter}
            onChange={(e) => onRoleFilter(e.target.value)}
            className="py-1.5 px-2 rounded-lg border border-slate-200 text-xs font-medium bg-white text-slate-800"
          >
            <option value="ALL">All Roles</option>
            <option value="CANDIDATE">Candidate</option>
            <option value="COMPANY_ADMIN">Company Admin</option>
            <option value="RECRUITER">Recruiter</option>
            <option value="HIRING_MANAGER">Hiring Manager</option>
            <option value="SYSTEM_ADMIN">System Admin</option>
          </select>
        </div>

        <div className="flex items-center gap-1.5 text-xs text-slate-600 font-semibold">
          <span>Status:</span>
          <select
            value={statusFilter}
            onChange={(e) => onStatusFilter(e.target.value)}
            className="py-1.5 px-2 rounded-lg border border-slate-200 text-xs font-medium bg-white text-slate-800"
          >
            <option value="ALL">All Status</option>
            <option value="ACTIVE">Active</option>
            <option value="PENDING_VERIFICATION">Pending</option>
            <option value="SUSPENDED">Suspended</option>
          </select>
        </div>
      </div>
    </div>
  );
};

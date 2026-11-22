import React from 'react';
import { Filter, Search, LayoutGrid, Table } from 'lucide-react';

interface Props {
  statusFilter: string;
  onStatusChange: (status: string) => void;
  audienceFilter?: string;
  onAudienceChange?: (audience: string) => void;
  search?: string;
  onSearchChange?: (search: string) => void;
  viewMode?: 'GRID' | 'TABLE';
  onViewModeChange?: (mode: 'GRID' | 'TABLE') => void;
  totalCount: number;
}

export const SubscriptionFilterToolbar: React.FC<Props> = ({
  statusFilter,
  onStatusChange,
  audienceFilter = 'ALL',
  onAudienceChange,
  search = '',
  onSearchChange,
  viewMode = 'TABLE',
  onViewModeChange,
  totalCount,
}) => {
  return (
    <div className="p-3.5 rounded-2xl bg-white border border-slate-200/80 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-3">
      <div className="flex flex-wrap items-center gap-2">
        {onSearchChange && (
          <div className="relative min-w-[220px]">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search tenant, plan, email..."
              value={search}
              onChange={(e) => onSearchChange(e.target.value)}
              className="w-full pl-9 pr-3 py-1.5 rounded-xl border border-slate-200 text-xs focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
            />
          </div>
        )}

        <select
          value={statusFilter}
          onChange={(e) => onStatusChange(e.target.value)}
          className="px-2.5 py-1.5 rounded-xl border border-slate-200 text-xs text-slate-700 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
        >
          <option value="ALL">All Statuses</option>
          <option value="ACTIVE">Active</option>
          <option value="IN_GRACE_PERIOD">In Grace Period</option>
          <option value="CANCEL_SCHEDULED">Cancel Scheduled</option>
          <option value="PAST_DUE">Past Due</option>
          <option value="TRIALING">Trialing</option>
          <option value="EXPIRED">Expired</option>
          <option value="CANCELLED">Cancelled</option>
        </select>

        {onAudienceChange && (
          <select
            value={audienceFilter}
            onChange={(e) => onAudienceChange(e.target.value)}
            className="px-2.5 py-1.5 rounded-xl border border-slate-200 text-xs text-slate-700 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
          >
            <option value="ALL">All Subscribers</option>
            <option value="COMPANY">Company Workspaces</option>
            <option value="INDIVIDUAL_USER">Candidate Passes</option>
          </select>
        )}
      </div>

      <div className="flex items-center gap-3">
        {onViewModeChange && (
          <div className="flex items-center p-0.5 rounded-xl bg-slate-100 border border-slate-200">
            <button
              type="button"
              onClick={() => onViewModeChange('TABLE')}
              className={`p-1.5 rounded-lg text-xs font-semibold flex items-center gap-1 cursor-pointer ${
                viewMode === 'TABLE' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-500 hover:text-slate-900'
              }`}
            >
              <Table className="w-3.5 h-3.5" />
            </button>
            <button
              type="button"
              onClick={() => onViewModeChange('GRID')}
              className={`p-1.5 rounded-lg text-xs font-semibold flex items-center gap-1 cursor-pointer ${
                viewMode === 'GRID' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-500 hover:text-slate-900'
              }`}
            >
              <LayoutGrid className="w-3.5 h-3.5" />
            </button>
          </div>
        )}

        <div className="flex items-center gap-1.5 text-xs text-slate-500 font-mono">
          <Filter className="w-3.5 h-3.5 text-slate-400" />
          <span>{totalCount} Subscriptions</span>
        </div>
      </div>
    </div>
  );
};

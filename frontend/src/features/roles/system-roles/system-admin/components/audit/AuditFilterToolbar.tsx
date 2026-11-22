import React from 'react';
import { Search, Filter, FileSpreadsheet, FileCode, List, LayoutGrid } from 'lucide-react';

export interface AuditFilterToolbarProps {
  search: string;
  typeFilter: string;
  actionFilter: string;
  viewMode: 'list' | 'grid';
  onSearchChange: (q: string) => void;
  onTypeChange: (t: string) => void;
  onActionChange: (a: string) => void;
  onViewModeChange: (mode: 'list' | 'grid') => void;
  onExport: (format: 'json' | 'csv') => void;
}

export const AuditFilterToolbar: React.FC<AuditFilterToolbarProps> = ({
  search,
  typeFilter,
  actionFilter,
  viewMode,
  onSearchChange,
  onTypeChange,
  onActionChange,
  onViewModeChange,
  onExport,
}) => {
  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-3 sm:p-4 flex flex-col md:flex-row items-center justify-between gap-3">
      {/* 1. Search Query Input */}
      <div className="relative w-full md:max-w-md">
        <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
        <input
          type="text"
          value={search}
          onChange={(e) => onSearchChange(e.target.value)}
          placeholder="Search by event ref, actor email, action, IP, target..."
          className="w-full pl-9 pr-4 py-2 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-800 placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500 transition-all"
        />
      </div>

      {/* 2. Filters, View Mode Toggle & Export Actions */}
      <div className="flex items-center gap-2.5 w-full md:w-auto justify-end flex-wrap">
        {/* Category / Type Filter */}
        <div className="flex items-center gap-1.5 text-xs text-slate-500">
          <Filter className="w-3.5 h-3.5 text-slate-400" />
          <select
            value={typeFilter}
            onChange={(e) => onTypeChange(e.target.value)}
            className="px-2.5 py-1.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-700 font-medium focus:outline-none focus:ring-2 focus:ring-blue-500/20 cursor-pointer"
          >
            <option value="ALL">All Categories</option>
            <option value="AUTHENTICATION">Authentication</option>
            <option value="USER_MANAGEMENT">User Management</option>
            <option value="ORGANIZATION">Organization</option>
            <option value="SYSTEM_OPERATION">System Operations</option>
            <option value="SECURITY">Security / Access</option>
            <option value="BILLING">Billing &amp; Finance</option>
          </select>
        </div>

        {/* Action Filter */}
        <select
          value={actionFilter}
          onChange={(e) => onActionChange(e.target.value)}
          className="px-2.5 py-1.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-700 font-medium focus:outline-none focus:ring-2 focus:ring-blue-500/20 cursor-pointer"
        >
          <option value="ALL">All Actions</option>
          <option value="LOGIN">LOGIN</option>
          <option value="LOGOUT">LOGOUT</option>
          <option value="ORGANIZATION_APPROVED">ORGANIZATION_APPROVED</option>
          <option value="ORGANIZATION_REJECTED">ORGANIZATION_REJECTED</option>
          <option value="USER_STATUS_UPDATED">USER_STATUS_UPDATED</option>
          <option value="PASSWORD_RESET">PASSWORD_RESET</option>
        </select>

        {/* View Mode Toggle: List vs Grid */}
        <div className="flex items-center p-0.5 bg-slate-100 rounded-xl border border-slate-200">
          <button
            type="button"
            onClick={() => onViewModeChange('list')}
            title="List View"
            className={`p-1.5 rounded-lg transition-all cursor-pointer ${
              viewMode === 'list' ? 'bg-white text-blue-600 shadow-2xs font-bold' : 'text-slate-500 hover:text-slate-800'
            }`}
          >
            <List className="w-3.5 h-3.5" />
          </button>
          <button
            type="button"
            onClick={() => onViewModeChange('grid')}
            title="Card Grid View"
            className={`p-1.5 rounded-lg transition-all cursor-pointer ${
              viewMode === 'grid' ? 'bg-white text-blue-600 shadow-2xs font-bold' : 'text-slate-500 hover:text-slate-800'
            }`}
          >
            <LayoutGrid className="w-3.5 h-3.5" />
          </button>
        </div>

        {/* Export Buttons */}
        <div className="flex items-center gap-1 pl-2 border-l border-slate-200">
          <button
            type="button"
            onClick={() => onExport('csv')}
            title="Export to CSV"
            className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 hover:text-blue-600 transition-colors text-xs font-semibold cursor-pointer"
          >
            <FileSpreadsheet className="w-3.5 h-3.5 text-emerald-600" />
            <span className="hidden sm:inline">CSV</span>
          </button>

          <button
            type="button"
            onClick={() => onExport('json')}
            title="Export to JSON"
            className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 hover:text-blue-600 transition-colors text-xs font-semibold cursor-pointer"
          >
            <FileCode className="w-3.5 h-3.5 text-indigo-600" />
            <span className="hidden sm:inline">JSON</span>
          </button>
        </div>
      </div>
    </div>
  );
};

import React from 'react';
import { Search, RefreshCw, Plus, LayoutGrid, List } from 'lucide-react';
import { JOB_SORT_OPTIONS, JOB_STATUS_FILTERS } from '../../data/company-jobs.data';

export interface CompanyJobsToolbarProps {
  search: string;
  status: string;
  department: string;
  location: string;
  sort: string;
  departments: string[];
  viewMode?: 'table' | 'cards';
  onViewModeChange?: (mode: 'table' | 'cards') => void;
  onSearchChange: (value: string) => void;
  onStatusChange: (value: string) => void;
  onDepartmentChange: (value: string) => void;
  onLocationChange: (value: string) => void;
  onSortChange: (value: string) => void;
  onRefresh: () => void;
  onCreateClick: () => void;
}

export const CompanyJobsToolbar: React.FC<CompanyJobsToolbarProps> = ({
  search, status, department, location, sort, departments,
  viewMode = 'table', onViewModeChange,
  onSearchChange, onStatusChange, onDepartmentChange, onLocationChange, onSortChange,
  onRefresh, onCreateClick,
}) => (
  <div className="rounded-2xl border border-slate-200/90 bg-white p-4 shadow-xs space-y-3">
    <div className="flex flex-wrap items-center justify-between gap-3">
      <div className="flex flex-wrap items-center gap-1.5">
        {JOB_STATUS_FILTERS.map((opt) => {
          const active = status === opt.value;
          return (
            <button
              key={opt.value || 'ALL'}
              type="button"
              onClick={() => onStatusChange(opt.value)}
              className={`px-3 py-1.5 rounded-xl text-xs font-medium transition-colors cursor-pointer ${
                active ? 'bg-slate-900 text-white' : 'bg-slate-100/80 text-slate-600 hover:bg-slate-200/70'
              }`}
            >
              {opt.label}
            </button>
          );
        })}
      </div>

      <div className="flex items-center gap-2">
        {onViewModeChange && (
          <div className="inline-flex rounded-xl border border-slate-200 bg-slate-50 p-0.5">
            <button
              type="button"
              onClick={() => onViewModeChange('table')}
              aria-label="Table view"
              className={`p-1.5 rounded-lg cursor-pointer ${viewMode === 'table' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-500'}`}
            >
              <List className="w-3.5 h-3.5" />
            </button>
            <button
              type="button"
              onClick={() => onViewModeChange('cards')}
              aria-label="Cards view"
              className={`p-1.5 rounded-lg cursor-pointer ${viewMode === 'cards' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-500'}`}
            >
              <LayoutGrid className="w-3.5 h-3.5" />
            </button>
          </div>
        )}
        <button
          type="button"
          onClick={onRefresh}
          className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700 cursor-pointer"
        >
          <RefreshCw className="w-3.5 h-3.5" /> Refresh
        </button>
        <button
          type="button"
          onClick={onCreateClick}
          className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-medium shadow-xs cursor-pointer"
        >
          <Plus className="w-3.5 h-3.5" /> Post New Job
        </button>
      </div>
    </div>

    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-2.5 pt-2 border-t border-slate-100">
      <div className="relative">
        <Search className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
        <input
          type="search" value={search} onChange={(e) => onSearchChange(e.target.value)}
          placeholder="Search title or req code..." aria-label="Search job postings"
          className="w-full pl-8 pr-3 py-2 text-xs rounded-xl border border-slate-200 bg-slate-50 focus:bg-white focus:outline-none"
        />
      </div>
      <input
        type="search" value={location} onChange={(e) => onLocationChange(e.target.value)}
        placeholder="Filter location..." aria-label="Filter by location"
        className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 bg-slate-50 focus:bg-white focus:outline-none"
      />
      <select value={department} onChange={(e) => onDepartmentChange(e.target.value)} aria-label="Filter by department" className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700">
        <option value="">All Departments</option>
        {departments.map((dept) => <option key={dept} value={dept}>{dept}</option>)}
      </select>
      <select value={sort} onChange={(e) => onSortChange(e.target.value)} aria-label="Sort jobs" className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700">
        {JOB_SORT_OPTIONS.map((opt) => <option key={opt.value} value={opt.value}>{opt.label}</option>)}
      </select>
    </div>
  </div>
);

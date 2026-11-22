import React, { useState } from 'react';
import { ChevronLeft, ChevronRight, Inbox } from 'lucide-react';
import { SystemAdminJobItem } from '../../types/system-admin.types';
import {
  SystemAdminJobCard,
  SystemAdminJobListItem,
  JobFilterToolbar,
} from '../../components/jobs';

export interface JobsListSectionProps {
  jobs: SystemAdminJobItem[];
  totalElements: number;
  page: number;
  totalPages: number;
  search: string;
  statusFilter: string;
  jobTypeFilter: string;
  isLoading: boolean;
  onSearchChange: (q: string) => void;
  onStatusChange: (s: string) => void;
  onJobTypeChange: (t: string) => void;
  onPageChange: (p: number) => void;
  onSelectJob: (job: SystemAdminJobItem) => void;
  onUpdateStatus?: (id: number, status: string, reason?: string) => Promise<boolean>;
}

export const JobsListSection: React.FC<JobsListSectionProps> = ({
  jobs,
  totalElements,
  page,
  totalPages,
  search,
  statusFilter,
  jobTypeFilter,
  isLoading,
  onSearchChange,
  onStatusChange,
  onJobTypeChange,
  onPageChange,
  onSelectJob,
  onUpdateStatus,
}) => {
  const [viewMode, setViewMode] = useState<'grid' | 'list'>('grid');

  return (
    <div className="space-y-4">
      {/* 1. Filter Toolbar with Search and Mode Switch */}
      <JobFilterToolbar
        search={search}
        statusFilter={statusFilter}
        jobTypeFilter={jobTypeFilter}
        viewMode={viewMode}
        onSearchChange={onSearchChange}
        onStatusChange={onStatusChange}
        onJobTypeChange={onJobTypeChange}
        onViewModeChange={setViewMode}
      />

      {/* 2. Loading State */}
      {isLoading && jobs.length === 0 ? (
        <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs font-semibold text-slate-400 flex flex-col items-center justify-center gap-3">
          <div className="w-7 h-7 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
          <span>Synchronizing platform job requisitions...</span>
        </div>
      ) : jobs.length === 0 ? (
        <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs text-slate-400 flex flex-col items-center justify-center gap-2">
          <Inbox className="w-10 h-10 text-slate-300 stroke-1" />
          <span className="font-semibold text-slate-600 text-sm">No job requisitions found</span>
          <span className="text-[11px] text-slate-400 max-w-sm">
            Try adjusting your search query, status filter, or employment type.
          </span>
        </div>
      ) : viewMode === 'list' ? (
        /* 3A. Enterprise Table / List View */
        <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-slate-50/80 border-b border-slate-200/90 text-[10px] font-bold uppercase tracking-wider text-slate-400">
                  <th className="py-3 px-4">Job Title &amp; Company</th>
                  <th className="py-3 px-4">Department &amp; Location</th>
                  <th className="py-3 px-4">Openings &amp; Views</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4">Created</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {jobs.map((job) => (
                  <SystemAdminJobListItem
                    key={job.id}
                    job={job}
                    onSelect={onSelectJob}
                  />
                ))}
              </tbody>
            </table>
          </div>
        </div>
      ) : (
        /* 3B. High-Density Card Grid with Interactive Hover Preview */
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {jobs.map((job) => (
            <SystemAdminJobCard
              key={job.id}
              job={job}
              onSelect={onSelectJob}
            />
          ))}
        </div>
      )}

      {/* 4. Pagination */}
      {totalElements > 0 && (
        <div className="flex flex-col sm:flex-row items-center justify-between gap-3 pt-2 text-xs text-slate-500">
          <div>
            Showing <span className="font-semibold text-slate-700">{jobs.length}</span> of{' '}
            <span className="font-semibold text-slate-700">{totalElements}</span> requisitions
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={page <= 0 || isLoading}
              onClick={() => onPageChange(page - 1)}
              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-xl border border-slate-200/80 bg-white hover:bg-slate-50 disabled:opacity-40 transition-colors cursor-pointer text-slate-700 font-medium"
            >
              <ChevronLeft className="w-3.5 h-3.5" />
              <span>Previous</span>
            </button>

            <span className="px-3 py-1 text-slate-500 font-medium">
              Page {page + 1} of {Math.max(1, totalPages)}
            </span>

            <button
              type="button"
              disabled={page + 1 >= totalPages || isLoading}
              onClick={() => onPageChange(page + 1)}
              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-xl border border-slate-200/80 bg-white hover:bg-slate-50 disabled:opacity-40 transition-colors cursor-pointer text-slate-700 font-medium"
            >
              <span>Next</span>
              <ChevronRight className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>
      )}
    </div>
  );
};

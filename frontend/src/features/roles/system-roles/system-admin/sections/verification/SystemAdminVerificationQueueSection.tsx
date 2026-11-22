import React from 'react';
import { ChevronLeft, ChevronRight, Inbox } from 'lucide-react';
import { CompanyVerificationItem } from '../../types/system-admin.types';
import {
  SystemAdminVerificationCard,
  VerificationFilterToolbar,
} from '../../components/verification';

export interface SystemAdminVerificationQueueSectionProps {
  items: CompanyVerificationItem[];
  totalElements: number;
  page: number;
  totalPages: number;
  search: string;
  statusFilter: string;
  riskFilter: string;
  isLoading: boolean;
  onSearchChange: (val: string) => void;
  onStatusChange: (val: string) => void;
  onRiskChange: (val: string) => void;
  onPageChange: (page: number) => void;
  onSelectVerification: (item: CompanyVerificationItem) => void;
}

export const SystemAdminVerificationQueueSection: React.FC<SystemAdminVerificationQueueSectionProps> = ({
  items,
  totalElements,
  page,
  totalPages,
  search,
  statusFilter,
  riskFilter,
  isLoading,
  onSearchChange,
  onStatusChange,
  onRiskChange,
  onPageChange,
  onSelectVerification,
}) => {
  return (
    <div className="space-y-4">
      {/* 1. Filter Toolbar */}
      <VerificationFilterToolbar
        search={search}
        statusFilter={statusFilter}
        riskFilter={riskFilter}
        onSearchChange={onSearchChange}
        onStatusChange={onStatusChange}
        onRiskChange={onRiskChange}
      />

      {/* 2. Cases Grid / Loading / Empty */}
      {isLoading && items.length === 0 ? (
        <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs font-semibold text-slate-400 flex flex-col items-center justify-center gap-3">
          <div className="w-7 h-7 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
          <span>Synchronizing live verification queue from backend engine...</span>
        </div>
      ) : items.length === 0 ? (
        <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs text-slate-400 flex flex-col items-center justify-center gap-2">
          <Inbox className="w-10 h-10 text-slate-300 stroke-1" />
          <span className="font-semibold text-slate-600 text-sm">No verification cases match your filters</span>
          <span className="text-[11px] text-slate-400 max-w-sm">
            All enterprise compliance requirements are satisfied or no pending items exist in this review segment.
          </span>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {items.map((item) => (
            <SystemAdminVerificationCard
              key={item.companyId}
              verification={item}
              onSelectVerification={onSelectVerification}
            />
          ))}
        </div>
      )}

      {/* 3. Pagination & Footer Summary */}
      {totalPages > 1 && (
        <div className="flex items-center justify-between gap-4 p-4 rounded-2xl bg-white border border-slate-200/90 shadow-2xs text-xs">
          <div className="text-slate-500 font-mono">
            Showing <strong className="text-slate-900">{items.length}</strong> of{' '}
            <strong className="text-slate-900">{totalElements}</strong> cases
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => onPageChange(page - 1)}
              disabled={page <= 0 || isLoading}
              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer font-bold"
            >
              <ChevronLeft className="w-3.5 h-3.5" />
              <span>Previous</span>
            </button>

            <span className="text-[11px] font-mono text-slate-400 px-2">
              Page {page + 1} of {Math.max(1, totalPages)}
            </span>

            <button
              type="button"
              onClick={() => onPageChange(page + 1)}
              disabled={page + 1 >= totalPages || isLoading}
              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer font-bold"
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

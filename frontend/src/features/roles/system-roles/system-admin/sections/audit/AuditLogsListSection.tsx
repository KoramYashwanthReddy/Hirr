import React, { useState } from 'react';
import { ChevronLeft, ChevronRight, Inbox, ShieldCheck } from 'lucide-react';
import { AuditLogItem } from '../../types/system-admin.types';
import { AuditLogCard, AuditLogListItem, AuditFilterToolbar } from '../../components/audit';

export interface AuditLogsListSectionProps {
  logs: AuditLogItem[];
  totalElements: number;
  page: number;
  totalPages: number;
  search: string;
  typeFilter: string;
  actionFilter: string;
  isLoading: boolean;
  onSearchChange: (q: string) => void;
  onTypeChange: (t: string) => void;
  onActionChange: (a: string) => void;
  onPageChange: (p: number) => void;
  onExport: (format: 'json' | 'csv') => void;
  onSelectLog: (log: AuditLogItem) => void;
}

export const AuditLogsListSection: React.FC<AuditLogsListSectionProps> = ({
  logs,
  totalElements,
  page,
  totalPages,
  search,
  typeFilter,
  actionFilter,
  isLoading,
  onSearchChange,
  onTypeChange,
  onActionChange,
  onPageChange,
  onExport,
  onSelectLog,
}) => {
  const [viewMode, setViewMode] = useState<'list' | 'grid'>('list');

  return (
    <div className="space-y-4">
      {/* 1. Filter Toolbar with View Mode Switch */}
      <AuditFilterToolbar
        search={search}
        typeFilter={typeFilter}
        actionFilter={actionFilter}
        viewMode={viewMode}
        onSearchChange={onSearchChange}
        onTypeChange={onTypeChange}
        onActionChange={onActionChange}
        onViewModeChange={setViewMode}
        onExport={onExport}
      />

      {/* 2. Loading State */}
      {isLoading && logs.length === 0 ? (
        <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs font-semibold text-slate-400 flex flex-col items-center justify-center gap-3">
          <div className="w-7 h-7 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
          <span>Synchronizing cryptographic audit ledger from backend...</span>
        </div>
      ) : logs.length === 0 ? (
        <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs text-slate-400 flex flex-col items-center justify-center gap-2">
          <Inbox className="w-10 h-10 text-slate-300 stroke-1" />
          <span className="font-semibold text-slate-600 text-sm">No audit records match your filters</span>
          <span className="text-[11px] text-slate-400 max-w-sm">
            Try adjusting your search query, event category, or action filter.
          </span>
        </div>
      ) : viewMode === 'list' ? (
        /* 3A. Enterprise Table / List View (Default) */
        <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-slate-50/80 border-b border-slate-200/90 text-[10px] font-bold uppercase tracking-wider text-slate-400">
                  <th className="py-3 px-4">Event Ref &amp; Time</th>
                  <th className="py-3 px-4">Action &amp; Payload</th>
                  <th className="py-3 px-4">Category</th>
                  <th className="py-3 px-4">Actor &amp; Target</th>
                  <th className="py-3 px-4">Outcome</th>
                  <th className="py-3 px-4 text-right">SHA-256 Proof</th>
                  <th className="py-3 px-4 text-right">Details</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {logs.map((log) => (
                  <AuditLogListItem
                    key={log.id}
                    log={log}
                    onSelect={onSelectLog}
                  />
                ))}
              </tbody>
            </table>
          </div>
        </div>
      ) : (
        /* 3B. Responsive Card Grid View */
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {logs.map((log) => (
            <AuditLogCard
              key={log.id}
              log={log}
              onSelect={onSelectLog}
            />
          ))}
        </div>
      )}

      {/* 4. Pagination */}
      {totalPages > 1 && (
        <div className="flex items-center justify-between gap-4 p-4 rounded-2xl bg-white border border-slate-200/90 shadow-2xs text-xs">
          <div className="text-slate-500 font-mono">
            Showing <strong className="text-slate-900">{logs.length}</strong> of{' '}
            <strong className="text-slate-900">{totalElements}</strong> recorded events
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

import React from 'react';
import {
  CheckCircle2,
  Clock,
  AlertTriangle,
  ChevronLeft,
  ChevronRight,
} from 'lucide-react';
import { SystemAdminCompanyItem } from '../../../types/system-admin.types';
import { SystemAdminCompanyCard } from '../cards/SystemAdminCompanyCard';
import { CompaniesFilterToolbar } from './CompaniesFilterToolbar';

export interface SystemAdminCompaniesTableProps {
  companies: SystemAdminCompanyItem[];
  totalCount: number;
  page: number;
  totalPages: number;
  query: string;
  tierFilter: string;
  statusFilter: string;
  isLoading: boolean;
  onSearch: (q: string) => void;
  onTierFilter: (t: string) => void;
  onStatusFilter: (s: string) => void;
  onPageChange: (p: number) => void;
  onSelectCompany?: (company: SystemAdminCompanyItem) => void;
}

export const SystemAdminCompaniesTable: React.FC<SystemAdminCompaniesTableProps> = ({
  companies,
  totalCount,
  page,
  totalPages,
  query,
  tierFilter,
  statusFilter,
  isLoading,
  onSearch,
  onTierFilter,
  onStatusFilter,
  onPageChange,
  onSelectCompany,
}) => {
  const getTierBadge = (tier: string) => {
    switch (tier) {
      case 'ENTERPRISE': return 'bg-purple-100 text-purple-900 border-purple-300';
      case 'GROWTH': return 'bg-blue-100 text-blue-900 border-blue-300';
      default: return 'bg-slate-100 text-slate-800 border-slate-300';
    }
  };

  const getStatusBadge = (status: string) => {
    if (status === 'VERIFIED') {
      return (
        <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-bold bg-emerald-100 text-emerald-900 border border-emerald-300">
          <CheckCircle2 className="w-3.5 h-3.5 text-emerald-700" />
          <span>Verified</span>
        </span>
      );
    }
    if (status === 'PENDING') {
      return (
        <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-bold bg-amber-100 text-amber-900 border border-amber-300">
          <Clock className="w-3.5 h-3.5 text-amber-700" />
          <span>Pending</span>
        </span>
      );
    }
    return (
      <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-bold bg-rose-100 text-rose-900 border border-rose-300">
        <AlertTriangle className="w-3.5 h-3.5 text-rose-700" />
        <span>Action Req.</span>
      </span>
    );
  };

  return (
    <div className="space-y-4">
      {/* 1. Search & Filter Bar Toolbar */}
      <CompaniesFilterToolbar
        query={query}
        tierFilter={tierFilter}
        statusFilter={statusFilter}
        onSearch={onSearch}
        onTierFilter={onTierFilter}
        onStatusFilter={onStatusFilter}
      />

      {/* 2. Section Heading */}
      <div className="flex items-center gap-1.5 text-sm font-bold font-display text-slate-900 pt-1 px-1">
        <span>All Registered Companies</span>
        <ChevronRight className="w-4 h-4 text-slate-400" />
      </div>

      {/* 3. Cards Grid (3 Cards Per Line Microsoft Store Style) */}
      {isLoading ? (
        <div className="bg-white rounded-2xl p-12 text-center text-xs font-semibold text-slate-500 border border-slate-200/90 shadow-xs">
          Loading company tenant cards...
        </div>
      ) : companies.length === 0 ? (
        <div className="bg-white rounded-2xl p-12 text-center text-xs font-semibold text-slate-500 border border-slate-200/90 shadow-xs">
          No companies found matching current filters.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {companies.map((c) => (
            <SystemAdminCompanyCard
              key={c.id}
              company={c}
              tierBadge={getTierBadge(c.tier)}
              statusBadge={getStatusBadge(c.verificationStatus)}
              onSelectCompany={onSelectCompany}
            />
          ))}
        </div>
      )}

      {/* 4. Pagination Bar Card */}
      <div className="bg-white rounded-xl border border-slate-200/90 shadow-xs px-4 py-3 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs font-medium text-slate-600">
        <div>
          Showing {companies.length} of {totalCount.toLocaleString()} registered companies
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => onPageChange(page - 1)}
            disabled={page <= 0 || isLoading}
            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg border border-slate-200 bg-white hover:bg-slate-50 disabled:opacity-40 cursor-pointer font-bold text-slate-700"
          >
            <ChevronLeft className="w-3.5 h-3.5" />
            <span>Previous</span>
          </button>
          <span className="font-mono font-bold text-slate-800">
            Page {page + 1} of {Math.max(1, totalPages)}
          </span>
          <button
            type="button"
            onClick={() => onPageChange(page + 1)}
            disabled={page >= totalPages - 1 || isLoading}
            className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg border border-slate-200 bg-white hover:bg-slate-50 disabled:opacity-40 cursor-pointer font-bold text-slate-700"
          >
            <span>Next</span>
            <ChevronRight className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>
    </div>
  );
};

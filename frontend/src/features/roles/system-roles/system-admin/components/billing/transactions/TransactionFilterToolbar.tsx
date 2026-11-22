import React from 'react';
import { Search, Filter } from 'lucide-react';

interface Props {
  statusFilter: string;
  onStatusChange: (status: string) => void;
  customerTypeFilter: string;
  onCustomerTypeChange: (type: string) => void;
  providerFilter: string;
  onProviderChange: (provider: string) => void;
  search: string;
  onSearchChange: (search: string) => void;
  totalCount: number;
}

export const TransactionFilterToolbar: React.FC<Props> = ({
  statusFilter,
  onStatusChange,
  customerTypeFilter,
  onCustomerTypeChange,
  providerFilter,
  onProviderChange,
  search,
  onSearchChange,
  totalCount,
}) => {
  return (
    <div className="p-3.5 rounded-2xl bg-white border border-slate-200/80 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-3">
      <div className="flex flex-wrap items-center gap-2">
        <div className="relative min-w-[220px]">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
          <input
            type="text"
            placeholder="Search txn ID, customer, order..."
            value={search}
            onChange={(e) => onSearchChange(e.target.value)}
            className="w-full pl-9 pr-3 py-1.5 rounded-xl border border-slate-200 text-xs focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
          />
        </div>

        <select
          value={statusFilter}
          onChange={(e) => onStatusChange(e.target.value)}
          className="px-2.5 py-1.5 rounded-xl border border-slate-200 text-xs text-slate-700 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
        >
          <option value="ALL">All Statuses</option>
          <option value="CAPTURED">Captured</option>
          <option value="FAILED">Failed</option>
          <option value="REFUNDED">Refunded</option>
          <option value="PENDING">Pending</option>
        </select>

        <select
          value={providerFilter}
          onChange={(e) => onProviderChange(e.target.value)}
          className="px-2.5 py-1.5 rounded-xl border border-slate-200 text-xs text-slate-700 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
        >
          <option value="ALL">All Gateways</option>
          <option value="RAZORPAY">Razorpay</option>
          <option value="STRIPE">Stripe</option>
          <option value="OFFLINE">Offline Bank Wire</option>
        </select>

        <select
          value={customerTypeFilter}
          onChange={(e) => onCustomerTypeChange(e.target.value)}
          className="px-2.5 py-1.5 rounded-xl border border-slate-200 text-xs text-slate-700 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
        >
          <option value="ALL">All Client Types</option>
          <option value="COMPANY">Companies</option>
          <option value="INDIVIDUAL_USER">Individual Users</option>
        </select>
      </div>

      <div className="flex items-center gap-1.5 text-xs text-slate-500 font-mono">
        <Filter className="w-3.5 h-3.5 text-slate-400" />
        <span>{totalCount} Transactions</span>
      </div>
    </div>
  );
};

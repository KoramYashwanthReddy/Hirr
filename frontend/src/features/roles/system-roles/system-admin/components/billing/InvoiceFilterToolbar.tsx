import React from 'react';
import { Search } from 'lucide-react';

interface Props {
  statusFilter: string;
  onStatusChange: (s: string) => void;
  paymentStatusFilter: string;
  onPaymentStatusChange: (s: string) => void;
  search: string;
  onSearchChange: (s: string) => void;
  totalCount: number;
}

export const InvoiceFilterToolbar: React.FC<Props> = ({
  statusFilter,
  onStatusChange,
  paymentStatusFilter,
  onPaymentStatusChange,
  search,
  onSearchChange,
  totalCount,
}) => {
  return (
    <div className="flex flex-col md:flex-row md:items-center justify-between gap-3 p-3 bg-white rounded-2xl border border-slate-200/80 shadow-xs">
      <div className="flex flex-wrap items-center gap-2">
        <div className="relative min-w-[200px]">
          <Search className="absolute left-3 top-2.5 w-3.5 h-3.5 text-slate-400" />
          <input
            type="text"
            value={search}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder="Search invoice number, client..."
            className="w-full pl-8 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
          />
        </div>

        <select
          value={paymentStatusFilter}
          onChange={(e) => onPaymentStatusChange(e.target.value)}
          className="px-2.5 py-1.5 text-xs rounded-xl border border-slate-200 bg-white font-medium text-slate-700 focus:outline-none"
        >
          <option value="ALL">All Payment States</option>
          <option value="PAID">Paid</option>
          <option value="UNPAID">Unpaid</option>
          <option value="REFUNDED">Refunded</option>
        </select>

        <select
          value={statusFilter}
          onChange={(e) => onStatusChange(e.target.value)}
          className="px-2.5 py-1.5 text-xs rounded-xl border border-slate-200 bg-white font-medium text-slate-700 focus:outline-none"
        >
          <option value="ALL">All Invoice States</option>
          <option value="ISSUED">Issued</option>
          <option value="PAID">Paid</option>
          <option value="VOID">Void</option>
        </select>
      </div>

      <div className="text-[11px] font-mono text-slate-400 shrink-0 px-2">
        Showing <span className="font-bold text-slate-700">{totalCount}</span> invoices
      </div>
    </div>
  );
};

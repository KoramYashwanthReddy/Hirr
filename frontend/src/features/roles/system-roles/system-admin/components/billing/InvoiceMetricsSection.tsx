import React from 'react';
import { Receipt, CheckCircle, Clock, AlertCircle } from 'lucide-react';
import { InvoiceMetrics } from '../../types/system-admin-billing.types';

interface Props {
  metrics: InvoiceMetrics | null;
}

export const InvoiceMetricsSection: React.FC<Props> = ({ metrics }) => {
  const currency = metrics?.currency || 'INR';
  const symbol = currency === 'INR' ? '₹' : '$';

  const cards = [
    {
      label: 'TOTAL BILLED',
      val: `${symbol}${(metrics?.totalInvoicedAmount ?? 0).toLocaleString()}`,
      sub: `${metrics?.totalInvoices ?? 0} invoices issued`,
      icon: Receipt,
      bg: 'bg-blue-50 text-blue-700 border-blue-200/60',
    },
    {
      label: 'COLLECTED REVENUE',
      val: `${symbol}${(metrics?.totalPaidAmount ?? 0).toLocaleString()}`,
      sub: `${metrics?.paidInvoices ?? 0} invoices settled`,
      icon: CheckCircle,
      bg: 'bg-emerald-50 text-emerald-700 border-emerald-200/60',
    },
    {
      label: 'OUTSTANDING AR',
      val: `${symbol}${(metrics?.totalOutstandingAmount ?? 0).toLocaleString()}`,
      sub: `${metrics?.pendingInvoices ?? 0} pending payment`,
      icon: Clock,
      bg: 'bg-amber-50 text-amber-700 border-amber-200/60',
    },
    {
      label: 'OVERDUE AR',
      val: `${metrics?.overdueInvoices ?? 0}`,
      sub: 'Actionable delinquent accounts',
      icon: AlertCircle,
      bg: 'bg-rose-50 text-rose-700 border-rose-200/60',
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <div className="flex items-center gap-2">
          <Receipt className="w-5 h-5 text-blue-600" />
          <h1 className="text-xl font-bold text-slate-900 tracking-tight">Invoices & Accounts Receivable</h1>
        </div>
        <p className="text-xs text-slate-500 mt-0.5">
          Comprehensive enterprise ledger, statutory tax breakdowns, automated collection telemetry, and billing records.
        </p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
        {cards.map((c, i) => {
          const Icon = c.icon;
          return (
            <div key={i} className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs flex items-center justify-between">
              <div>
                <p className="text-[10px] font-mono uppercase tracking-wider font-semibold text-slate-400">{c.label}</p>
                <p className="text-2xl font-bold text-slate-900 mt-1">{c.val}</p>
                <p className="text-[11px] text-slate-500 mt-0.5">{c.sub}</p>
              </div>
              <div className={`w-11 h-11 rounded-xl flex items-center justify-center border ${c.bg}`}>
                <Icon className="w-5 h-5" />
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

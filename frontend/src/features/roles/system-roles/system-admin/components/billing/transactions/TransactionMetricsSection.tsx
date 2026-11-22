import React from 'react';
import { CreditCard, CheckCircle2, AlertOctagon, RotateCcw } from 'lucide-react';
import { TransactionMetrics } from '../../../types/system-admin-billing.types';

interface Props {
  metrics: TransactionMetrics | null;
}

export const TransactionMetricsSection: React.FC<Props> = ({ metrics }) => {
  const symbol = metrics?.currency === 'INR' ? '₹' : '$';

  const cards = [
    {
      label: 'TRANSACTION VOLUME',
      val: `${symbol}${(metrics?.totalVolume ?? 0).toLocaleString()}`,
      sub: `${metrics?.totalTransactions ?? 0} total gateway requests`,
      icon: CreditCard,
      color: 'bg-blue-50 text-blue-700 border-blue-200/60',
    },
    {
      label: 'SETTLED & CAPTURED',
      val: `${metrics?.successfulTransactions ?? 0}`,
      sub: 'Authorizations captured',
      icon: CheckCircle2,
      color: 'bg-emerald-50 text-emerald-700 border-emerald-200/60',
    },
    {
      label: 'FAILED AUTHORIZATIONS',
      val: `${metrics?.failedTransactions ?? 0}`,
      sub: 'Declined or timed-out orders',
      icon: AlertOctagon,
      color: 'bg-rose-50 text-rose-700 border-rose-200/60',
    },
    {
      label: 'REFUNDED CHARGES',
      val: `${symbol}${(metrics?.refundVolume ?? 0).toLocaleString()}`,
      sub: `${metrics?.refundedTransactions ?? 0} dispute settlements`,
      icon: RotateCcw,
      color: 'bg-amber-50 text-amber-700 border-amber-200/60',
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <div className="flex items-center gap-2">
          <CreditCard className="w-5 h-5 text-blue-600" />
          <h1 className="text-xl font-bold text-slate-900 tracking-tight font-display">
            Payment Transactions & Refunds Ledger
          </h1>
        </div>
        <p className="text-xs text-slate-500 mt-0.5">
          Real-time gateway captures, fraud-flagged authorizations, dispute timelines, and administrative refunds.
        </p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
        {cards.map((c, i) => {
          const Icon = c.icon;
          return (
            <div
              key={i}
              className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs flex items-center justify-between"
            >
              <div>
                <p className="text-[10px] font-mono uppercase tracking-wider font-semibold text-slate-400">
                  {c.label}
                </p>
                <p className="text-2xl font-black text-slate-900 mt-1 font-display">{c.val}</p>
                <p className="text-[11px] text-slate-500 mt-0.5">{c.sub}</p>
              </div>
              <div className={`w-11 h-11 rounded-xl flex items-center justify-center border ${c.color}`}>
                <Icon className="w-5 h-5" />
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

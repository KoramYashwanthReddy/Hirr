import React from 'react';
import { DollarSign, TrendingUp, FileCheck, Layers, ArrowUpRight } from 'lucide-react';
import { BillingOverviewData } from '../../../types/system-admin-billing.types';

interface Props {
  overview: BillingOverviewData | null;
}

export const BillingOverviewMetricsSection: React.FC<Props> = ({ overview }) => {
  const cards = [
    {
      label: 'TOTAL REVENUE',
      value: overview?.totalRevenue || '₹0',
      subtext: overview?.totalRevenueSubtext || 'Billing cycle to date',
      icon: DollarSign,
      color: 'bg-emerald-50 text-emerald-700 border-emerald-200/60',
      trending: Boolean(overview?.totalRevenue && overview.totalRevenue !== '₹0'),
    },
    {
      label: 'MONTHLY RECURRING (MRR)',
      value: overview?.mrr || '₹0',
      subtext: `ARR: ${overview?.arr || '₹0'} projected`,
      icon: TrendingUp,
      color: 'bg-blue-50 text-blue-700 border-blue-200/60',
    },
    {
      label: 'ACTIVE TENANT SUBSCRIPTIONS',
      value: String(overview?.activeSubscriptions ?? 0),
      subtext: `${overview?.activeCompanies ?? 0} companies, ${(overview?.totalUsers ?? 0).toLocaleString()} users`,
      icon: Layers,
      color: 'bg-indigo-50 text-indigo-700 border-indigo-200/60',
    },
    {
      label: 'COLLECTION SUCCESS RATE',
      value: overview?.collectionRate || '0.0%',
      subtext: `${overview?.pendingInvoices ?? 0} pending, ${overview?.overdueInvoices ?? 0} overdue`,
      icon: FileCheck,
      color: 'bg-purple-50 text-purple-700 border-purple-200/60',
    },
  ];

  return (
    <section className="space-y-4">
      <div>
        <div className="flex items-center gap-2">
          <div className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse" />
          <h1 className="text-xl font-bold text-slate-900 tracking-tight font-display">
            Financial & Subscription Health
          </h1>
        </div>
        <p className="text-xs text-slate-500 mt-0.5">
          Enterprise revenue telemetry, multi-tenant subscription ledger, and billing infrastructure controls.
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
                <div className="flex items-baseline gap-1.5 mt-1">
                  <p className="text-2xl font-black text-slate-900 font-display">{c.value}</p>
                  {c.trending && <ArrowUpRight className="w-4 h-4 text-emerald-600 inline" />}
                </div>
                <p className="text-[11px] text-slate-500 mt-0.5">{c.subtext}</p>
              </div>
              <div className={`w-11 h-11 rounded-xl flex items-center justify-center border ${c.color}`}>
                <Icon className="w-5 h-5" />
              </div>
            </div>
          );
        })}
      </div>
    </section>
  );
};

import React from 'react';
import { Tag, CheckCircle2, TicketPercent, Plus } from 'lucide-react';
import { CouponMetrics } from '../../../types/system-admin-billing.types';

interface Props {
  metrics: CouponMetrics | null;
  onOpenCreate: () => void;
}

export const CouponMetricsSection: React.FC<Props> = ({ metrics, onOpenCreate }) => {
  const symbol = metrics?.currency === 'INR' ? '₹' : '$';

  const cards = [
    {
      label: 'ACTIVE PROMOTIONS',
      val: String(metrics?.activeCoupons ?? 0),
      sub: 'Live discount campaigns in catalog',
      icon: Tag,
      color: 'bg-blue-50 text-blue-700 border-blue-200/60',
    },
    {
      label: 'TOTAL REDEMPTIONS',
      val: String(metrics?.totalRedemptions ?? 0),
      sub: 'Applied across customer checkouts',
      icon: CheckCircle2,
      color: 'bg-emerald-50 text-emerald-700 border-emerald-200/60',
    },
    {
      label: 'TOTAL DISCOUNT GRANTED',
      val: `${symbol}${(metrics?.totalDiscountGranted ?? 0).toLocaleString()}`,
      sub: 'Acquisition incentive value granted',
      icon: TicketPercent,
      color: 'bg-purple-50 text-purple-700 border-purple-200/60',
    },
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <Tag className="w-5 h-5 text-blue-600" />
            <h1 className="text-xl font-bold text-slate-900 tracking-tight font-display">
              Coupons & Discount Governance
            </h1>
          </div>
          <p className="text-xs text-slate-500 mt-0.5">
            Configure enterprise discount codes, promotional credits, redemption ceilings, and campaign validity.
          </p>
        </div>
        <button
          type="button"
          onClick={onOpenCreate}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 transition-colors shadow-xs cursor-pointer self-start sm:self-auto"
        >
          <Plus className="w-4 h-4" />
          Create Promo Code
        </button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3.5">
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

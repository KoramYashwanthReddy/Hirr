import React from 'react';
import { DollarSign, ArrowUpRight, ShieldCheck } from 'lucide-react';
import { billingOperationsStyles } from '../../../styles/billing-operations.styles';

export const CollectionsRecoveryCard: React.FC = () => {
  return (
    <div className={billingOperationsStyles.card}>
      <div className={billingOperationsStyles.cardHeader}>
        <div>
          <h2 className={billingOperationsStyles.cardTitle}>
            <DollarSign className="w-4 h-4 text-teal-600" />
            <span>Collections &amp; Recovery Pipeline</span>
          </h2>
          <p className={billingOperationsStyles.cardSubtitle}>
            Cash velocity, rolling 30-day recovery rates, and credit memo issuance
          </p>
        </div>
        <span className={billingOperationsStyles.badgeGreen}>94.6% Recovered</span>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="p-4 rounded-xl border border-slate-200 bg-slate-50 space-y-1">
          <span className="text-[11px] font-semibold text-slate-500">Auto-Recovered via Smart Dunning</span>
          <div className="text-xl font-bold font-mono text-emerald-700 flex items-center gap-1">
            <span>$38,420</span>
            <ArrowUpRight className="w-4 h-4 text-emerald-600" />
          </div>
          <span className="text-[10px] text-slate-500">89.6% of initial failed invoices</span>
        </div>

        <div className="p-4 rounded-xl border border-slate-200 bg-slate-50 space-y-1">
          <span className="text-[11px] font-semibold text-slate-500">Manual Specialist Collections</span>
          <div className="text-xl font-bold font-mono text-teal-700 flex items-center gap-1">
            <span>$3,190</span>
            <ArrowUpRight className="w-4 h-4 text-teal-600" />
          </div>
          <span className="text-[10px] text-slate-500">Wire / ACH customer follow-ups</span>
        </div>

        <div className="p-4 rounded-xl border border-slate-200 bg-slate-50 space-y-1">
          <span className="text-[11px] font-semibold text-slate-500">Uncollectible Bad Debt Written Off</span>
          <div className="text-xl font-bold font-mono text-slate-700">
            <span>$1,240</span>
          </div>
          <span className="text-[10px] text-slate-500">Well below 1.5% GAAP tolerance</span>
        </div>
      </div>
    </div>
  );
};

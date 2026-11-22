import React from 'react';
import { CreditCard, RefreshCw, CheckCircle2, ShieldCheck } from 'lucide-react';
import { BillingAdminMetrics } from '../../../types/billing-admin.types';
import { billingAdminStyles } from '../../../styles/billing-admin.styles';

export interface BillingAdminHeaderProps {
  metrics: BillingAdminMetrics;
  isLoading: boolean;
  onRefresh: () => void;
}

export const BillingAdminHeader: React.FC<BillingAdminHeaderProps> = ({
  metrics,
  isLoading,
  onRefresh,
}) => {
  return (
    <div className={billingAdminStyles.headerBanner}>
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-emerald-400">
            <CreditCard className="w-4 h-4" />
            <span>SaaS Billing &amp; Subscriptions Architecture</span>
            <span className="text-slate-400">&bull;</span>
            <span className="text-slate-300">Role: BILLING_ADMIN</span>
          </div>

          <h1 className="text-2xl font-bold font-display tracking-tight text-white mt-1.5 flex items-center gap-3">
            <span>Enterprise Billing Administration</span>
            <span className="inline-flex items-center gap-1 px-3 py-1 rounded-full text-xs font-semibold bg-emerald-500/20 text-emerald-300 border border-emerald-400/30">
              <CheckCircle2 className="w-3.5 h-3.5" />
              <span>MRR: {metrics.mrrFormatted}</span>
            </span>
          </h1>

          <p className="text-xs text-slate-300 mt-1.5 max-w-2xl leading-relaxed">
            Active Subscriptions: {metrics.activeSubscribersCount.toLocaleString()} &bull; Dunning Involuntary Churn Rate: {metrics.failedDunningRatePct}% &bull; Multi-gateway idempotency locks active.
          </p>
        </div>

        <div className="flex items-center gap-3 self-end md:self-center">
          <div className="hidden sm:flex items-center gap-1.5 text-xs text-slate-300 bg-white/10 px-3 py-1.5 rounded-lg border border-white/10">
            <ShieldCheck className="w-3.5 h-3.5 text-emerald-400" />
            <span>PCI DSS Level 1 Compliant</span>
          </div>

          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/20 text-white border border-white/20 transition-all cursor-pointer disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-emerald-400 ${isLoading ? 'animate-spin' : ''}`} />
            <span>{isLoading ? 'Syncing...' : 'Sync Gateway'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};

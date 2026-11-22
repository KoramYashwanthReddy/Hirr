import React from 'react';
import { FileSpreadsheet, RefreshCw, CheckCircle2, ShieldCheck } from 'lucide-react';
import { BillingOpsMetrics } from '../../../types/billing-operations.types';
import { billingOperationsStyles } from '../../../styles/billing-operations.styles';

export interface BillingOperationsHeaderProps {
  metrics: BillingOpsMetrics;
  isLoading: boolean;
  onRefresh: () => void;
}

export const BillingOperationsHeader: React.FC<BillingOperationsHeaderProps> = ({
  metrics,
  isLoading,
  onRefresh,
}) => {
  return (
    <div className={billingOperationsStyles.headerBanner}>
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-teal-400">
            <FileSpreadsheet className="w-4 h-4" />
            <span>Billing Operations &amp; Accounts Receivable</span>
            <span className="text-slate-400">&bull;</span>
            <span className="text-slate-300">Role: BILLING_OPERATIONS_SPECIALIST</span>
          </div>

          <h1 className="text-2xl font-bold font-display tracking-tight text-white mt-1.5 flex items-center gap-3">
            <span>Billing Operations Command</span>
            <span className="inline-flex items-center gap-1 px-3 py-1 rounded-full text-xs font-semibold bg-teal-500/20 text-teal-300 border border-teal-400/30">
              <CheckCircle2 className="w-3.5 h-3.5" />
              <span>Pending Invoices: {metrics.pendingInvoicesCount}</span>
            </span>
          </h1>

          <p className="text-xs text-slate-300 mt-1.5 max-w-2xl leading-relaxed">
            Uncollected Receivable Volume: {metrics.uncollectedTotalFormatted} &bull; Dunning Recovery Success Rate: {metrics.dunningRecoveryRatePct}% &bull; Settlement daily reconciliation active.
          </p>
        </div>

        <div className="flex items-center gap-3 self-end md:self-center">
          <div className="hidden sm:flex items-center gap-1.5 text-xs text-slate-300 bg-white/10 px-3 py-1.5 rounded-lg border border-white/10">
            <ShieldCheck className="w-3.5 h-3.5 text-teal-400" />
            <span>Automated Daily Reconciliation</span>
          </div>

          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/20 text-white border border-white/20 transition-all cursor-pointer disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-teal-400 ${isLoading ? 'animate-spin' : ''}`} />
            <span>{isLoading ? 'Syncing...' : 'Sync Invoices'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};

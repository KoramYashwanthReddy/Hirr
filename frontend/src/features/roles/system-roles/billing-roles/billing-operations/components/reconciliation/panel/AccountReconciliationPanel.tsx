import React from 'react';
import { Scale, CheckCircle2 } from 'lucide-react';
import { BillingReconciliationSummary } from '../../../types/billing-operations.types';
import { billingOperationsStyles } from '../../../styles/billing-operations.styles';

export interface AccountReconciliationPanelProps {
  reconciliation: BillingReconciliationSummary;
}

export const AccountReconciliationPanel: React.FC<AccountReconciliationPanelProps> = ({
  reconciliation,
}) => {
  return (
    <div className={billingOperationsStyles.card}>
      <div className={billingOperationsStyles.cardHeader}>
        <div>
          <h2 className={billingOperationsStyles.cardTitle}>
            <Scale className="w-4 h-4 text-teal-600" />
            <span>Daily Ledger &amp; Gateway Settlement Reconciliation</span>
          </h2>
          <p className={billingOperationsStyles.cardSubtitle}>
            End-of-day bank payouts, Stripe settlement reconciliation, and unallocated credits
          </p>
        </div>
        <span className={billingOperationsStyles.badgeGreen}>
          <CheckCircle2 className="w-3 h-3" />
          <span>{reconciliation.settlementBatchStatus}</span>
        </span>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="p-3 rounded-lg border border-slate-200 bg-white">
          <span className="text-[11px] text-slate-500 font-medium block">Total Settled Volume Today</span>
          <span className="text-lg font-bold font-mono text-slate-900 mt-1 block">
            {reconciliation.reconciledTodayFormatted}
          </span>
          <span className="text-[10px] text-emerald-600">Zero unsettled variances</span>
        </div>

        <div className="p-3 rounded-lg border border-slate-200 bg-white">
          <span className="text-[11px] text-slate-500 font-medium block">Gateway Mismatch Discrepancies</span>
          <span className="text-lg font-bold font-mono text-slate-900 mt-1 block">
            {reconciliation.gatewayDiscrepancyCount}
          </span>
          <span className="text-[10px] text-slate-500">100% gateway ledger alignment</span>
        </div>

        <div className="p-3 rounded-lg border border-slate-200 bg-white">
          <span className="text-[11px] text-slate-500 font-medium block">Unallocated Customer Credits</span>
          <span className="text-lg font-bold font-mono text-amber-700 mt-1 block">
            {reconciliation.unallocatedCreditsCount}
          </span>
          <span className="text-[10px] text-amber-600">Pending customer invoice match</span>
        </div>
      </div>
    </div>
  );
};

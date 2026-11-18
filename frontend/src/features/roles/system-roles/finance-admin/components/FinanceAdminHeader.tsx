import React from 'react';
import { DollarSign, RefreshCw, TrendingUp, AlertTriangle } from 'lucide-react';
import { FinanceMetricsData } from '../types/finance-admin.types';
import { financeAdminStyles } from '../styles/finance-admin.styles';

interface FinanceAdminHeaderProps {
  data: FinanceMetricsData;
  isLoading: boolean;
  onRefresh: () => void;
  onReconcile: () => void;
  isExecuting: boolean;
}

export const FinanceAdminHeader: React.FC<FinanceAdminHeaderProps> = ({
  data,
  isLoading,
  onRefresh,
  onReconcile,
  isExecuting,
}) => {
  return (
    <div className={financeAdminStyles.headerBanner}>
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-indigo-400">
            <DollarSign className="w-4 h-4" />
            <span>Enterprise Financial Operations &amp; Billing Ledger</span>
            <span className="text-slate-500">&bull;</span>
            <span className="text-slate-300">Role: FINANCE_ADMIN</span>
          </div>

          <h1 className="text-2xl font-bold font-display tracking-tight text-white mt-1.5 flex items-center gap-3">
            <span>Treasury &amp; Candidate Credits Ledger</span>
            <span className="inline-flex items-center gap-1 px-3 py-1 rounded-full text-xs font-semibold bg-emerald-500/20 text-emerald-300 border border-emerald-400/30">
              <TrendingUp className="w-3.5 h-3.5" />
              <span>MRR: {data.mrrFormatted}</span>
            </span>
          </h1>

          <p className="text-xs text-slate-300 mt-1.5 max-w-2xl leading-relaxed">
            Annual Run Rate (ARR): {data.arrFormatted} &bull; Burn Rate: {data.burnRateFormatted} &bull;
            Active Disputes: {data.activeDisputesCount} &bull; SLA Breach Liability: {data.slaBreachPenaltyExposure}.
          </p>
        </div>

        <div className="flex items-center gap-2 self-end md:self-center">
          <button
            type="button"
            onClick={onReconcile}
            disabled={isExecuting}
            className={financeAdminStyles.buttonPrimary}
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isExecuting ? 'animate-spin' : ''}`} />
            <span>Reconcile Ledgers</span>
          </button>

          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/20 text-white border border-white/20 transition-all cursor-pointer disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-indigo-400 ${isLoading ? 'animate-spin' : ''}`} />
            <span>{isLoading ? 'Syncing...' : 'Sync Data'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};

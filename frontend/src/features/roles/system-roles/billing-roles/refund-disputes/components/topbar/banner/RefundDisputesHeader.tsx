import React from 'react';
import { ShieldAlert, RefreshCw, AlertTriangle, ShieldCheck } from 'lucide-react';
import { RefundDisputesMetrics } from '../../../types/refund-disputes.types';
import { refundDisputesStyles } from '../../../styles/refund-disputes.styles';

export interface RefundDisputesHeaderProps {
  metrics: RefundDisputesMetrics;
  isLoading: boolean;
  onRefresh: () => void;
}

export const RefundDisputesHeader: React.FC<RefundDisputesHeaderProps> = ({
  metrics,
  isLoading,
  onRefresh,
}) => {
  return (
    <div className={refundDisputesStyles.headerBanner}>
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-rose-400">
            <ShieldAlert className="w-4 h-4" />
            <span>Fraud Prevention &amp; Payment Disputes</span>
            <span className="text-slate-400">&bull;</span>
            <span className="text-slate-300">Role: REFUND_DISPUTE_SPECIALIST</span>
          </div>

          <h1 className="text-2xl font-bold font-display tracking-tight text-white mt-1.5 flex items-center gap-3">
            <span>Refunds &amp; Chargeback Arbitration</span>
            <span className="inline-flex items-center gap-1 px-3 py-1 rounded-full text-xs font-semibold bg-rose-500/20 text-rose-300 border border-rose-400/30">
              <AlertTriangle className="w-3.5 h-3.5" />
              <span>Active Disputes: {metrics.activeDisputesCount}</span>
            </span>
          </h1>

          <p className="text-xs text-slate-300 mt-1.5 max-w-2xl leading-relaxed">
            Disputed Volume: {metrics.disputedVolumeFormatted} &bull; Chargeback Win Rate: {metrics.chargebackWinRatePct}% &bull; Card network compliance arbitration active.
          </p>
        </div>

        <div className="flex items-center gap-3 self-end md:self-center">
          <div className="hidden sm:flex items-center gap-1.5 text-xs text-slate-300 bg-white/10 px-3 py-1.5 rounded-lg border border-white/10">
            <ShieldCheck className="w-3.5 h-3.5 text-rose-400" />
            <span>Automated Evidence Packaging</span>
          </div>

          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/20 text-white border border-white/20 transition-all cursor-pointer disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-rose-400 ${isLoading ? 'animate-spin' : ''}`} />
            <span>{isLoading ? 'Syncing...' : 'Sync Disputes'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};

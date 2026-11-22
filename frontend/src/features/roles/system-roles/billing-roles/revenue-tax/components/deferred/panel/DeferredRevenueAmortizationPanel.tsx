import React from 'react';
import { Layers, RotateCcw } from 'lucide-react';
import { revenueTaxStyles } from '../../../styles/revenue-tax.styles';

export interface DeferredRevenueAmortizationPanelProps {
  isExecuting: boolean;
  onRecalculate: () => void;
}

export const DeferredRevenueAmortizationPanel: React.FC<DeferredRevenueAmortizationPanelProps> = ({
  isExecuting,
  onRecalculate,
}) => {
  return (
    <div className={revenueTaxStyles.card}>
      <div className={revenueTaxStyles.cardHeader}>
        <div>
          <h2 className={revenueTaxStyles.cardTitle}>
            <Layers className="w-4 h-4 text-violet-600" />
            <span>Deferred Revenue Amortization &amp; Contract Liabilities</span>
          </h2>
          <p className={revenueTaxStyles.cardSubtitle}>
            Annual upfront subscription liability schedules and straight-line recognition daily runs
          </p>
        </div>
        <button
          type="button"
          onClick={onRecalculate}
          disabled={isExecuting}
          className={revenueTaxStyles.buttonSecondary}
        >
          <RotateCcw className={`w-3.5 h-3.5 text-violet-600 ${isExecuting ? 'animate-spin' : ''}`} />
          <span>Recalculate Schedules</span>
        </button>
      </div>

      <div className="p-4 rounded-xl border border-slate-200 bg-slate-50 grid grid-cols-1 sm:grid-cols-3 gap-4 text-xs">
        <div>
          <span className="text-slate-500 block">Current Deferred Liabilities</span>
          <span className="text-lg font-bold font-mono text-slate-900 mt-0.5 block">$1,240,500</span>
          <span className="text-[10px] text-slate-400">142 annual upfront contracts</span>
        </div>
        <div>
          <span className="text-slate-500 block">Amortization Daily Run</span>
          <span className="text-lg font-bold font-mono text-emerald-700 mt-0.5 block">+$3,445 / day</span>
          <span className="text-[10px] text-emerald-600">Automated midnight recognition</span>
        </div>
        <div>
          <span className="text-slate-500 block">Audit Certification</span>
          <span className="text-lg font-bold font-mono text-violet-700 mt-0.5 block">SOC-1 Type II</span>
          <span className="text-[10px] text-slate-400">Continuous ledger attestation</span>
        </div>
      </div>
    </div>
  );
};

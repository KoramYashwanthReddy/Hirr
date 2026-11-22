import React from 'react';
import { ShieldCheck, ShieldAlert, CreditCard } from 'lucide-react';

export const RefundDisputesFooter: React.FC = () => {
  return (
    <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs mt-6">
      <div className="flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-slate-500">
        <div className="flex flex-wrap items-center gap-3">
          <div className="flex items-center gap-1.5 font-medium text-slate-700">
            <ShieldAlert className="w-3.5 h-3.5 text-rose-500" />
            <span>Card Network Dispute Gateway: Synchronized</span>
          </div>
          <span className="text-slate-300 hidden sm:inline">&bull;</span>
          <div className="flex items-center gap-1.5">
            <CreditCard className="w-3.5 h-3.5 text-sky-500" />
            <span>Escrow Balance Holds: $3,840</span>
          </div>
        </div>

        <div className="flex items-center gap-1.5 text-emerald-600 font-medium">
          <ShieldCheck className="w-3.5 h-3.5 text-emerald-500" />
          <span>Chargeback Ratio: 0.12% (Threshold &lt; 0.90%)</span>
        </div>
      </div>
    </div>
  );
};

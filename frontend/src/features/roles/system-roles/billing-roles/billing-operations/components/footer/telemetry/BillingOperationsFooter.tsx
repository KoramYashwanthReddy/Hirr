import React from 'react';
import { ShieldCheck, Database, FileSpreadsheet } from 'lucide-react';

export const BillingOperationsFooter: React.FC = () => {
  return (
    <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs mt-6">
      <div className="flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-slate-500">
        <div className="flex flex-wrap items-center gap-3">
          <div className="flex items-center gap-1.5 font-medium text-slate-700">
            <FileSpreadsheet className="w-3.5 h-3.5 text-teal-500" />
            <span>Accounts Receivable Queue: 28 items</span>
          </div>
          <span className="text-slate-300 hidden sm:inline">&bull;</span>
          <div className="flex items-center gap-1.5">
            <Database className="w-3.5 h-3.5 text-sky-500" />
            <span>Bank Settlement Stream: Reconciled</span>
          </div>
        </div>

        <div className="flex items-center gap-1.5 text-teal-600 font-medium">
          <ShieldCheck className="w-3.5 h-3.5 text-teal-500" />
          <span>Double-Entry Billing Ledger Verified</span>
        </div>
      </div>
    </div>
  );
};

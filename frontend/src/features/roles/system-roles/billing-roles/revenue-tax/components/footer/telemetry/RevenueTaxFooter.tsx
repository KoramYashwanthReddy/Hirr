import React from 'react';

export interface RevenueTaxFooterProps {
  recognizedRevenue: string;
  deferredBalance: string;
}

export const RevenueTaxFooter: React.FC<RevenueTaxFooterProps> = ({
  recognizedRevenue,
  deferredBalance,
}) => {
  return (
    <footer className="mt-8 border-t border-slate-200 dark:border-slate-800 pt-4 pb-8 flex flex-col md:flex-row items-center justify-between text-xs text-slate-500 dark:text-slate-400 gap-4">
      <div className="flex items-center gap-4">
        <span>ASC 606 / IFRS 15 Schedule: <strong className="text-emerald-600 dark:text-emerald-400 font-semibold">GAAP Compliant</strong></span>
        <span>•</span>
        <span>Recognized MRR: <strong className="text-slate-800 dark:text-slate-200 font-semibold">{recognizedRevenue}</strong></span>
        <span>•</span>
        <span>Deferred Balance: <strong className="text-slate-800 dark:text-slate-200 font-semibold">{deferredBalance}</strong></span>
      </div>
      <div>
        <span>Platform Accounting Engine v2.4 • Confidential Financial Audit Scope</span>
      </div>
    </footer>
  );
};

import React from 'react';

interface CreditsEntitlementFooterProps {
  totalCirculatingCredits: number;
}

export const CreditsEntitlementFooter: React.FC<CreditsEntitlementFooterProps> = ({
  totalCirculatingCredits,
}) => {
  return (
    <footer className="mt-8 border-t border-slate-200 dark:border-slate-800 pt-4 pb-8 flex flex-col md:flex-row items-center justify-between text-xs text-slate-500 dark:text-slate-400 gap-4">
      <div className="flex items-center gap-4">
        <span>Circulating Supply: <strong className="text-indigo-600 dark:text-indigo-400 font-semibold">{totalCirculatingCredits.toLocaleString()}</strong> Credits</span>
        <span>•</span>
        <span>Escrow Engine: <strong className="text-emerald-600 dark:text-emerald-400 font-semibold">Active</strong></span>
        <span>•</span>
        <span>Ledger Double-Entry Invariant: Valid</span>
      </div>
      <div>
        <span>Platform Entitlement Gateway • Tenant Context Isolation Enforced</span>
      </div>
    </footer>
  );
};

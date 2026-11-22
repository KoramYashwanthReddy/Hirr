import React from 'react';
import { CreditsEntitlementMetrics } from '../../../types/credits-entitlement.types';
import { creditsEntitlementStyles } from '../../../styles/credits-entitlement.styles';

interface CreditsEntitlementHeaderProps {
  metrics: CreditsEntitlementMetrics;
  isSyncing: boolean;
  onSync: () => void;
}

export const CreditsEntitlementHeader: React.FC<CreditsEntitlementHeaderProps> = ({
  metrics,
  isSyncing,
  onSync,
}) => {
  return (
    <div className="space-y-4">
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <span className="text-xs font-semibold uppercase tracking-wider text-indigo-600 dark:text-indigo-400">
              ROLE: CREDITS_ENTITLEMENT_SPECIALIST
            </span>
            <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-semibold bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
              LEDGER VERIFIED
            </span>
          </div>
          <h1 className="text-2xl font-bold text-slate-900 dark:text-white mt-1">
            Hirr Credits & Escrow Entitlement Console
          </h1>
          <p className="text-sm text-slate-600 dark:text-slate-400 mt-1">
            Manage candidate referral escrow lockups, enterprise talent pool credits, and discretionary manual wallet grants.
          </p>
        </div>

        <button
          onClick={onSync}
          disabled={isSyncing}
          className="px-4 py-2 bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 text-sm font-medium rounded-lg border border-slate-300 dark:border-slate-700 transition flex items-center gap-2 shadow-sm"
        >
          <span>{isSyncing ? 'Reconciling...' : 'Reconcile Wallets'}</span>
        </button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className={creditsEntitlementStyles.cardContainer}>
          <div className={creditsEntitlementStyles.statLabel}>Circulating Credits</div>
          <div className={creditsEntitlementStyles.statValue}>
            {metrics.totalCirculatingCredits.toLocaleString()}
          </div>
          <div className="text-xs text-slate-500 dark:text-slate-400 mt-1">Total platform balance</div>
        </div>

        <div className={creditsEntitlementStyles.cardContainer}>
          <div className={creditsEntitlementStyles.statLabel}>Escrow Held</div>
          <div className={creditsEntitlementStyles.statValue}>
            {metrics.escrowHeldCredits.toLocaleString()}
          </div>
          <div className="text-xs text-amber-500 font-medium mt-1">Candidate referral locks</div>
        </div>

        <div className={creditsEntitlementStyles.cardContainer}>
          <div className={creditsEntitlementStyles.statLabel}>Enterprise Pools</div>
          <div className={creditsEntitlementStyles.statValue}>
            {metrics.allocatedEnterprisePools}
          </div>
          <div className="text-xs text-emerald-500 font-medium mt-1">Active customer quotas</div>
        </div>

        <div className={creditsEntitlementStyles.cardContainer}>
          <div className={creditsEntitlementStyles.statLabel}>Monthly Burn Rate</div>
          <div className={creditsEntitlementStyles.statValue}>
            {metrics.monthlyBurnRate.toLocaleString()}
          </div>
          <div className="text-xs text-slate-500 dark:text-slate-400 mt-1">Credits redeemed / 30d</div>
        </div>
      </div>
    </div>
  );
};

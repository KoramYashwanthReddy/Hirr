import React from 'react';
import { EnterpriseCreditPoolItem } from '../../../types/credits-entitlement.types';
import { creditsEntitlementStyles } from '../../../styles/credits-entitlement.styles';

interface EnterpriseCreditPoolsCardProps {
  pools: EnterpriseCreditPoolItem[];
}

export const EnterpriseCreditPoolsCard: React.FC<EnterpriseCreditPoolsCardProps> = ({ pools }) => {
  const getBadgeClass = (status: EnterpriseCreditPoolItem['status']) => {
    switch (status) {
      case 'active':
        return creditsEntitlementStyles.badgeActive;
      case 'warning':
        return creditsEntitlementStyles.badgeWarning;
      case 'exhausted':
        return creditsEntitlementStyles.badgeExhausted;
      default:
        return creditsEntitlementStyles.badgeActive;
    }
  };

  return (
    <div className={creditsEntitlementStyles.cardContainer}>
      <div className="flex items-center justify-between mb-4">
        <div>
          <h2 className="text-base font-semibold text-slate-900 dark:text-white">
            Enterprise Talent Pool Allotments
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400">
            Real-time balance monitoring for contractually allocated company credit wallets
          </p>
        </div>
        <span className="text-xs text-slate-400">Automated Quota Replenishment: Enabled</span>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left text-sm text-slate-600 dark:text-slate-300">
          <thead className="text-xs uppercase bg-slate-50 dark:bg-slate-800 text-slate-500 dark:text-slate-400 border-y border-slate-200 dark:border-slate-800">
            <tr>
              <th className="py-2.5 px-4 font-semibold">Company</th>
              <th className="py-2.5 px-4 font-semibold">Plan Tier</th>
              <th className="py-2.5 px-4 font-semibold">Allocated</th>
              <th className="py-2.5 px-4 font-semibold">Consumed</th>
              <th className="py-2.5 px-4 font-semibold">Remaining</th>
              <th className="py-2.5 px-4 font-semibold">Status</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
            {pools.map((p) => {
              const pctUsed = Math.round((p.consumedCredits / p.allocatedCredits) * 100);
              return (
                <tr key={p.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/50">
                  <td className="py-3 px-4 font-medium text-slate-900 dark:text-white">
                    {p.companyName}
                  </td>
                  <td className="py-3 px-4 text-xs font-mono">{p.planTier}</td>
                  <td className="py-3 px-4 font-mono">{p.allocatedCredits.toLocaleString()}</td>
                  <td className="py-3 px-4 font-mono">{p.consumedCredits.toLocaleString()} ({pctUsed}%)</td>
                  <td className="py-3 px-4 font-mono font-semibold text-slate-900 dark:text-white">
                    {p.remainingCredits.toLocaleString()}
                  </td>
                  <td className="py-3 px-4">
                    <span className={getBadgeClass(p.status)}>
                      {p.status.toUpperCase()}
                    </span>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
};

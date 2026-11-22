import React from 'react';
import { ReferralRewardEscrowItem } from '../../../types/credits-entitlement.types';
import { creditsEntitlementStyles } from '../../../styles/credits-entitlement.styles';

interface ReferralRewardEscrowMonitorProps {
  escrows: ReferralRewardEscrowItem[];
}

export const ReferralRewardEscrowMonitor: React.FC<ReferralRewardEscrowMonitorProps> = ({
  escrows,
}) => {
  return (
    <div className={creditsEntitlementStyles.cardContainer}>
      <div className="flex items-center justify-between mb-4">
        <div>
          <h2 className="text-base font-semibold text-slate-900 dark:text-white">
            Referral Reward Escrow Hold Monitor
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400">
            Smart contract escrow locks for successful candidate placement rewards pending 90-day retention
          </p>
        </div>
        <span className="text-xs text-indigo-500 font-medium">90-Day Retention Lock Policy</span>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left text-sm text-slate-600 dark:text-slate-300">
          <thead className="text-xs uppercase bg-slate-50 dark:bg-slate-800 text-slate-500 dark:text-slate-400 border-y border-slate-200 dark:border-slate-800">
            <tr>
              <th className="py-2.5 px-4 font-semibold">Ref ID</th>
              <th className="py-2.5 px-4 font-semibold">Placed Candidate</th>
              <th className="py-2.5 px-4 font-semibold">Referrer Company</th>
              <th className="py-2.5 px-4 font-semibold">Escrow Held</th>
              <th className="py-2.5 px-4 font-semibold">Maturity Date</th>
              <th className="py-2.5 px-4 font-semibold">State</th>
              <th className="py-2.5 px-4 font-semibold text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
            {escrows.map((e) => (
              <tr key={e.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/50">
                <td className="py-3 px-4 font-mono text-xs">{e.referralId}</td>
                <td className="py-3 px-4 font-medium text-slate-900 dark:text-white">
                  {e.candidateName}
                </td>
                <td className="py-3 px-4">{e.referrerCompany}</td>
                <td className="py-3 px-4 font-mono font-semibold text-indigo-600 dark:text-indigo-400">
                  {e.escrowCredits.toLocaleString()} Credits
                </td>
                <td className="py-3 px-4 text-xs font-mono">{e.lockExpiryDate}</td>
                <td className="py-3 px-4">
                  <span
                    className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-semibold ${
                      e.status === 'eligible'
                        ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20'
                        : 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20'
                    }`}
                  >
                    {e.status.toUpperCase()}
                  </span>
                </td>
                <td className="py-3 px-4 text-right">
                  <button
                    disabled={e.status !== 'eligible'}
                    className="px-2.5 py-1 text-xs font-medium bg-indigo-50 hover:bg-indigo-100 dark:bg-indigo-950/40 dark:hover:bg-indigo-900/40 text-indigo-700 dark:text-indigo-300 border border-indigo-200 dark:border-indigo-800 rounded disabled:opacity-40"
                  >
                    Release Escrow
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};

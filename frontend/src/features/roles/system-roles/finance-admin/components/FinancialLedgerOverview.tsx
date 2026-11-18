import React from 'react';
import { Coins, Flame, ShieldAlert, Award } from 'lucide-react';
import { CreditLedgerInfo } from '../types/finance-admin.types';
import { financeAdminStyles } from '../styles/finance-admin.styles';

interface FinancialLedgerOverviewProps {
  credits: CreditLedgerInfo;
  slaPenalty: string;
}

export const FinancialLedgerOverview: React.FC<FinancialLedgerOverviewProps> = ({
  credits,
  slaPenalty,
}) => {
  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      <div className={financeAdminStyles.card}>
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-emerald-50 text-emerald-600">
            <Coins className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider">
              Issued Credits Total
            </div>
            <div className="text-xl font-bold font-display text-slate-900 mt-0.5">
              {credits.totalIssued.toLocaleString()}
            </div>
          </div>
        </div>
        <div className="text-[11px] text-slate-500 mt-3 pt-2 border-t border-slate-100">
          Redeemed: {credits.totalRedeemed.toLocaleString()} credits
        </div>
      </div>

      <div className={financeAdminStyles.card}>
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-indigo-50 text-indigo-600">
            <Award className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider">
              Active Credit Reserve
            </div>
            <div className="text-xl font-bold font-display text-slate-900 mt-0.5">
              {credits.reserveBalance.toLocaleString()}
            </div>
          </div>
        </div>
        <div className="text-[11px] text-slate-500 mt-3 pt-2 border-t border-slate-100">
          Available balance for candidate rewards
        </div>
      </div>

      <div className={financeAdminStyles.card}>
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-amber-50 text-amber-600">
            <Flame className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider">
              Daily Credit Velocity
            </div>
            <div className="text-xl font-bold font-display text-slate-900 mt-0.5">
              {credits.burnRatePerDay} / day
            </div>
          </div>
        </div>
        <div className="text-[11px] text-slate-500 mt-3 pt-2 border-t border-slate-100">
          Platform-wide candidate redemption rate
        </div>
      </div>

      <div className={financeAdminStyles.card}>
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-slate-50 text-slate-600">
            <ShieldAlert className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider">
              SLA Penalty Liability
            </div>
            <div className="text-xl font-bold font-display text-slate-900 mt-0.5">{slaPenalty}</div>
          </div>
        </div>
        <div className="text-[11px] text-slate-500 mt-3 pt-2 border-t border-slate-100">
          0 breaches across all enterprise tiers
        </div>
      </div>
    </div>
  );
};
